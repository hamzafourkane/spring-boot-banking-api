package ma.bank;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

@Entity
@Getter @NoArgsConstructor
public class Customer extends User {
    @Column(unique = true, nullable = false) String identityRef;

    Customer(String identityRef, String username, String firstname, String lastname) {
        super(username, firstname, lastname);
        this.identityRef = identityRef;
    }

    public String getMessage() { return "Client créé"; }
}

interface Customers extends JpaRepository<Customer, Long> {
    Optional<Customer> findByIdentityRef(String identityRef);
}
