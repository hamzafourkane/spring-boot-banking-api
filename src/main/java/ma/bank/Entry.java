package ma.bank;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name = "movements")
@Getter @NoArgsConstructor
public class Entry {
    enum Kind { CREDIT, DEBIT }

    @Id @GeneratedValue Long id;
    LocalDateTime createdAt = LocalDateTime.now();
    @ManyToOne(optional = false) Account bankAccount;
    @ManyToOne(optional = false) User user;
    @Enumerated(EnumType.STRING) Kind transactionType;
    @Column(precision = 18, scale = 2) BigDecimal amount;

    Entry(Account account, User actor, Kind kind, BigDecimal amount) {
        this.bankAccount = account;
        this.user = actor;
        this.transactionType = kind;
        this.amount = amount;
    }
}

interface Entries extends JpaRepository<Entry, Long> {
    List<Entry> findByBankAccountOrderById(Account account);
    boolean existsByUser(User user);
    boolean existsByBankAccount(Account account);
}
