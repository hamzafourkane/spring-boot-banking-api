package ma.bank;

import com.fasterxml.jackson.databind.JsonNode;
import io.grpc.*;
import jakarta.xml.ws.BindingProvider;
import ma.bank.client.soap.BankService;
import ma.bank.connector.BankServiceGrpc;
import ma.bank.connector.Contract.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "grpc.port=0")
class ConnectorTest {
    @Autowired Server server;
    @Autowired TestRestTemplate http;
    @LocalServerPort int port;

    private static final String API = "/api/rest/";
    private static final String CUSTOMER = API + "customer";
    private static final String ACCOUNT = API + "bank";
    private static final String TX = API + "transaction";

    private JsonNode graph(String query) {
        var result = http.postForObject("/graphql", Map.of("query", query), JsonNode.class);
        assertThat(result.has("errors")).as(result.toString()).isFalse();
        return result.path("data");
    }

    @Test
    void restValidationAndLifecycle() {
        var error = http.postForEntity(CUSTOMER + "/create", Map.of("username", ""), JsonNode.class);
        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(error.getBody().path("details").size()).isEqualTo(4);
        var created = http.postForEntity(CUSTOMER + "/create",
                new Bank.NewCustomer("TEMP", "temp", "Sara", "Amrani"), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        http.put(CUSTOMER + "/update/TEMP", new Bank.Update("sara", "Sara", "Amrani"));
        assertThat(http.getForObject(CUSTOMER + "?identity=TEMP", JsonNode.class).path("username").asText())
                .isEqualTo("sara");
        assertThat(graph("""
                mutation { updateCustomer(identityRef:"TEMP",dto:{username:"sara",firstname:"Sarah",lastname:"Amrani"})
                  { firstname } }
                """).at("/updateCustomer/firstname").asText()).isEqualTo("Sarah");
        http.delete(CUSTOMER + "/delete/TEMP");
        assertThat(http.getForEntity(CUSTOMER + "?identity=TEMP", String.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(http.exchange(CUSTOMER + "/delete/C1", HttpMethod.DELETE, null, String.class)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        var paths = http.getForObject("/api-docs", JsonNode.class).path("paths");
        assertThat(paths.has(CUSTOMER + "/all")).isTrue();
        assertThat(paths.has(ACCOUNT + "/create")).isTrue();
        assertThat(paths.has(TX + "/create")).isTrue();
    }

    @Test
    void crossProtocolOperations() {
        String url = "http://127.0.0.1:" + port + "/api/soap/BankService";
        assertThat(http.getForObject(url + "?wsdl", String.class)).contains("createWirerTransfer");
        var soap = new BankService().getBankPort();
        ((BindingProvider) soap).getRequestContext().put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, url);
        var channel = ManagedChannelBuilder.forAddress("127.0.0.1", server.getPort()).usePlaintext().build();
        try {
            var grpc = BankServiceGrpc.newBlockingStub(channel).withDeadlineAfter(30, TimeUnit.SECONDS);
            grpc.createCustomer(CreateCustomerRequest.newBuilder().setIdentityRef("MC").setUsername("mc")
                    .setFirstname("Lina").setLastname("Ali").build());
            assertThat(soap.customerByIdentity("MC").getFirstname()).isEqualTo("Lina");
            grpc.updateCustomer(UpdateCustomerRequest.newBuilder().setIdentityRef("MC")
                    .setUpdatedCustomer(UpdatedCustomerDTO.newBuilder().setUsername("lina")
                            .setFirstname("Lina").setLastname("Alaoui")).build());
            assertThat(grpc.customerByIdentity(CustomerByIdentityRequest.newBuilder().setIdentityRef("MC").build())
                    .getCustomer().getLastname()).isEqualTo("Alaoui");
            assertThat(grpc.customers(CustomersRequest.getDefaultInstance()).getCustomersCount()).isGreaterThan(2);
            grpc.deleteCustomer(DeleteCustomerRequest.newBuilder().setIdentityRef("MC").build());
            var customer = new ma.bank.client.soap.CustomerView();
            customer.setIdentityRef("MC");
            customer.setFirstname("Lina");
            customer.setLastname("Ali");
            customer.setUsername("mc");
            soap.createCustomer(customer);
            customer.setUsername("lina");
            soap.updateCustomer("MC", customer);
            assertThat(soap.customers()).anyMatch(c -> c.getUsername().equals("lina"));

            var account = http.postForEntity(ACCOUNT + "/create",
                    new Bank.Opening("MC1", "MC", BigDecimal.valueOf(100)), JsonNode.class);
            assertThat(account.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            grpc.addBankAccount(AddBankAccountRequest.newBuilder().setRib("MC2").setCustomerIdentityRef("MC").build());
            assertThat(grpc.bankAccounts(BankAccountsRequest.getDefaultInstance()).getBankAccountCount())
                    .isGreaterThanOrEqualTo(4);
            var rejected = http.postForEntity(TX + "/create",
                    new Bank.Transfer("MC1", "MC2", BigDecimal.valueOf(100), "guichet"), JsonNode.class);
            assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(rejected.getBody().path("message").asText()).isEqualTo("Solde insuffisant");
            assertThat(soap.bankAccountByRib("MC1").getAmount()).isEqualByComparingTo("100");

            var result = http.postForEntity(TX + "/create",
                    new Bank.Transfer("MC1", "MC2", BigDecimal.valueOf(20), "guichet"), JsonNode.class);
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(grpc.bankAccountByRib(BankAccountByRibRequest.newBuilder().setRib("MC1").build())
                    .getBankAccount().getAmount()).isEqualTo(80);
            soap.createWirerTransfer("MC1", "MC2", new BigDecimal("10.50"), "lina");
            grpc.addWirerTransfer(AddWirerTransferRequest.newBuilder().setRibFrom("MC1").setRibTo("MC2")
                    .setAmount(4.5).setUsername("guichet").build());
            assertThat(graph("{bankAccountByRib(rib:\"MC1\"){amount}}")
                    .at("/bankAccountByRib/amount").asDouble()).isEqualTo(65);
            assertThat(soap.getTransactions("MC1", null, null)).hasSize(3);
            assertThat(grpc.getTransactions(GetTransactionsRequest.newBuilder().setRib("MC2").build())
                    .getTransaction(0).getUser().getUsername()).isEqualTo("guichet");
            assertThat(http.getForObject(TX + "?rib=MC1", JsonNode.class).size()).isEqualTo(3);
            assertThat(http.getForObject(ACCOUNT + "?rib=MC2", JsonNode.class).path("amount").asDouble()).isEqualTo(35);
        } finally {
            channel.shutdownNow();
        }
    }
}
