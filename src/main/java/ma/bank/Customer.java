package ma.bank;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

@Entity
@Getter @NoArgsConstructor @AllArgsConstructor
public class Customer {
    @Id String identityRef;
    @Column(unique = true) String username;
    String firstname;
    String lastname;

    public String getMessage() { return "Client créé"; }
}

interface Customers extends JpaRepository<Customer, String> {
    Optional<Customer> findByUsername(String username);
}
