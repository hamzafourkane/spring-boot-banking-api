package ma.bank;

import io.grpc.*;
import io.grpc.stub.StreamObserver;
import ma.bank.proto.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "grpc.port=0")
class BankTest {
    @Autowired Server server;
    @Autowired TestRestTemplate http;
    @LocalServerPort int port;

    @Test
    void localEditor() {
        String page = http.getForObject("/graphiql?path=/graphql", String.class);
        assertThat(page).contains("GraphiQL.createFetcher").doesNotContain("unpkg.com");
        var assets = java.util.regex.Pattern.compile("(?:src|href)=\"(/vendor/[^\"]+)\"").matcher(page);
        int count = 0;
        while (assets.find()) {
            var response = http.getForEntity(assets.group(1), byte[].class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotEmpty();
            count++;
        }
        assertThat(count).isEqualTo(6);
    }
    String graph(String query) {
        return http.postForObject("/graphql", Map.of("query", query), String.class);
    }

    String soap(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_XML);
        String xml = """
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" xmlns:b="urn:bank">
                  <s:Body>%s</s:Body>
                </s:Envelope>
                """.formatted(body);
        return http.postForObject("/soap/bank", new HttpEntity<>(xml, headers), String.class);
    }

    @Test
    void contract() throws Exception {
        String wsdl = http.getForObject("/soap/bank?wsdl", String.class);
        assertThat(wsdl).contains("BankService", "createAccount", "deleteAccount");
        Files.writeString(Path.of("target/bank.wsdl"), wsdl.replace(":" + port + "/", ":8080/"));
    }

    @Test
    void customerAndAccount() {
        assertThat(graph("""
            mutation { createCustomer(dto:{identityRef:"C3", username:"salma", firstname:"Salma", lastname:"Amrani"})
            { username message } }
            """)).contains("salma").doesNotContain("errors");
        assertThat(graph("""
            mutation { addBankAccount(dto:{rib:"RIB3",customerIdentityRef:"C3",amount:0})
            { amount customer { username } } }
            """)).contains("salma").doesNotContain("errors");
        assertThat(graph("""
            { customerByIdentity(identity:"C3") { bankAccounts { rib } } }
            """)).contains("RIB3");
        assertThat(soap("<b:deleteAccount><rib>RIB3</rib></b:deleteAccount>")).contains("deleteAccountResponse");
        assertThat(graph("{bankAccountByRib(rib:\"RIB3\"){amount}}")).contains("Compte inconnu");
    }

    @Test
    void sharedBalanceAndRollback() throws Exception {
        String transfer = """
            mutation { addWirerTransfer(dto:{ribFrom:"RIB1",ribTo:"RIB2",amount:25.50,username:"amina"})
              {transactionFrom {amount transactionType} transactionTo {transactionType}} }
            """;
        assertThat(soap("<b:updateStatus><rib>RIB2</rib><status>BLOCKED</status></b:updateStatus>")).contains("BLOCKED");
        assertThat(graph(transfer)).contains("Compte bloqué");
        assertThat(soap("<b:updateStatus><rib>RIB2</rib><status>OPENED</status></b:updateStatus>")).contains("OPENED");
        assertThat(graph(transfer)).contains("DEBIT", "CREDIT").doesNotContain("errors");

        ManagedChannel channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
        try {
            var client = BankingGrpc.newBlockingStub(channel).withDeadlineAfter(10, TimeUnit.SECONDS);
            var key = AccountKey.newBuilder().setRib("RIB1").build();
            assertThat(client.balance(key).getCents()).isEqualTo(97450);
            var async = BankingGrpc.newStub(channel);
            assertThat(send(async, false, 100, 200)).containsExactly(97750L);
            assertThatThrownBy(() -> send(async, false, 100, -1)).hasCauseInstanceOf(StatusRuntimeException.class);
            assertThat(send(async, true, 10, 20)).containsExactly(97760L, 97780L);
            var history = new ArrayList<String>();
            client.history(key).forEachRemaining(m -> history.add(m.getType()));
            assertThat(history).containsExactly("DEBIT", "CREDIT", "CREDIT", "CREDIT", "CREDIT");
        } finally {
            channel.shutdownNow();
        }
        assertThat(soap("<b:getAccount><rib>RIB1</rib></b:getAccount>")).contains("977.8");
        assertThat(graph("""
            { bankAccountByRib(rib:"RIB1"){amount}
              getTransactions(rib:"RIB1",dateFrom:"2000-01-01"){transactionType user {username}} }
            """)).contains("977.8", "amina", "CREDIT").doesNotContain("errors");
    }

    private List<Long> send(BankingGrpc.BankingStub client, boolean live, long... cents) throws Exception {
        var done = new CompletableFuture<List<Long>>();
        var observer = new StreamObserver<Snapshot>() {
            final List<Long> balances = new ArrayList<>();
            public void onNext(Snapshot value) { balances.add(value.getCents()); }
            public void onError(Throwable error) { done.completeExceptionally(error); }
            public void onCompleted() { done.complete(balances); }
        };
        var stream = live ? client.liveDeposits(observer) : client.depositBatch(observer);
        for (long value : cents)
            stream.onNext(Deposit.newBuilder().setRib("RIB1").setCents(value).build());
        stream.onCompleted();
        return done.get(10, TimeUnit.SECONDS);
    }
}
