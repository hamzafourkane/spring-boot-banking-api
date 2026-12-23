package ma.bank;

import jakarta.xml.ws.BindingProvider;
import ma.bank.client.soap.BankService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "grpc.port=0")
class SoapClientTest {
    @LocalServerPort int port;

    @Test
    void generatedClientManagesAccount() {
        var client = new BankService().getBankPort();
        ((BindingProvider) client).getRequestContext().put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY,
                "http://127.0.0.1:" + port + "/soap/bank");

        var account = client.createAccount("SOAP1", "C1", BigDecimal.ZERO);
        assertThat(account.getRib()).isEqualTo("SOAP1");
        assertThat(client.getAccount("SOAP1").getIdentity()).isEqualTo("C1");
        assertThat(client.updateStatus("SOAP1", "BLOCKED").getStatus()).isEqualTo("BLOCKED");
        client.deleteAccount("SOAP1");
        assertThat(client.listAccounts()).noneMatch(a -> a.getRib().equals("SOAP1"));
    }
}
