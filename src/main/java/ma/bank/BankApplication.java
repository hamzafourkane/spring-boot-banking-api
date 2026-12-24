package ma.bank;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import jakarta.xml.ws.Endpoint;
import org.apache.cxf.Bus;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;

@SpringBootApplication
public class BankApplication {
    public static void main(String[] args) {
        SpringApplication.run(BankApplication.class, args);
    }

    @Bean
    Endpoint soap(Bus bus, Bank bank) {
        EndpointImpl endpoint = new EndpointImpl(bus, new BankSoap(bank));
        endpoint.publish("/bank");
        return endpoint;
    }

    @Bean(initMethod = "start", destroyMethod = "shutdownNow")
    Server grpc(Bank bank, @Value("${grpc.port}") int port) throws IOException {
        return NettyServerBuilder.forAddress(new InetSocketAddress("127.0.0.1", port))
                .addService(new BankGrpc(bank))
                .addService(new BankServiceConnector(bank)).build();
    }

    @Bean
    CommandLineRunner demo(Bank bank, Users users) {
        return args -> {
            users.save(new User("guichet", "Agent", "Banque"));
            bank.create(new Bank.NewCustomer("C1", "amina", "Amina", "Alaoui"));
            bank.create(new Bank.NewCustomer("C2", "omar", "Omar", "Idrissi"));
            bank.open(new Bank.Opening("RIB1", "C1", new BigDecimal("1000")));
            bank.open(new Bank.Opening("RIB2", "C2", new BigDecimal("500")));
        };
    }
}
