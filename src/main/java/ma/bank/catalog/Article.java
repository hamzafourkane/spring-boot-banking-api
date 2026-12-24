package ma.bank.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Entity
@Getter @Setter @NoArgsConstructor
public class Article {
    @Id @GeneratedValue
    private Long id;
    private String description;
    private BigDecimal price;
    private Double quantity;

    @ManyToOne
    private Categorie categorie;

    Article(String description, BigDecimal price, double quantity, Categorie categorie) {
        this.description = description;
        this.price = price;
        this.quantity = quantity;
        this.categorie = categorie;
    }
}
