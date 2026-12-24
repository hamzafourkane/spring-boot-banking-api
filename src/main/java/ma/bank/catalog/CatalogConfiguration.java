package ma.bank.catalog;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.math.BigDecimal;
import java.util.List;

@Configuration
@OpenAPIDefinition(info = @Info(title = "Catalogue des articles et catégories", version = "1.0"))
class CatalogConfiguration {
    @Bean
    CommandLineRunner catalogDemo(CategorieRepository categories, ArticleRepository articles) {
        return args -> {
            var groups = categories.saveAll(List.of(new Categorie("CATEGORIE_1"),
                    new Categorie("CATEGORIE_2"), new Categorie("CATEGORIE_3")));
            for (int i = 1; i <= 5; i++) {
                articles.save(new Article("Article_" + i, BigDecimal.valueOf(4000 + 1000L * i),
                        10.0 * i, groups.get((i - 1) / 2)));
            }
        };
    }
}
