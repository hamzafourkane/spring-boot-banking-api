package ma.bank.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter @Setter @NoArgsConstructor
public class Categorie {
    @Id @GeneratedValue
    private Long id;
    @Column(unique = true, nullable = false)
    private String categorie;

    @OneToMany(mappedBy = "categorie")
    private List<Article> articles = new ArrayList<>();

    Categorie(String categorie) {
        this.categorie = categorie;
    }
}
