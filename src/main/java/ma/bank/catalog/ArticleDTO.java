package ma.bank.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.rest.core.config.Projection;
import java.math.BigDecimal;

@Projection(name = "articleDTO", types = Article.class)
public interface ArticleDTO {
    Long getId();

    @Value("#{target.description}")
    String getDesc();

    BigDecimal getPrice();

    @Value("#{target.quantity}")
    Double getQuant();

    @Value("#{target.categorie?.categorie}")
    String getCat();
}
