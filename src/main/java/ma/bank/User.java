package ma.bank;

import jakarta.persistence.*;
import lombok.*;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name = "bank_users")
@Inheritance(strategy = InheritanceType.JOINED)
@Getter @NoArgsConstructor
public class User {
    @Id @GeneratedValue Long id;
    @Column(unique = true, nullable = false) String username;
    String firstname;
    String lastname;

    User(String username, String firstname, String lastname) {
        this.username = username;
        this.firstname = firstname;
        this.lastname = lastname;
    }
}

interface Users extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
}
