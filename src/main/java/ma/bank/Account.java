package ma.bank;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Getter @NoArgsConstructor
public class Account {
    public enum Status { OPENED, BLOCKED, CLOSED }

    @Id @GeneratedValue Long id;
    @Column(unique = true, nullable = false) String rib;
    @Version Long version;
    @ManyToOne(optional = false) Customer customer;
    @Column(precision = 18, scale = 2) BigDecimal amount;
    @Enumerated(EnumType.STRING) Status accountStatus = Status.OPENED;
    LocalDateTime createdAt = LocalDateTime.now();

    Account(String rib, Customer owner, BigDecimal amount) {
        this.rib = rib;
        this.customer = owner;
        this.amount = amount;
    }

    public String getMessage() { return "Compte créé"; }
}

interface Accounts extends JpaRepository<Account, Long> {
    java.util.Optional<Account> findByRib(String rib);
    List<Account> findByCustomer(Customer customer);
}
