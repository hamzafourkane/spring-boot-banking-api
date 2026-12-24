package ma.bank;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.net.URI;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "grpc.port=0")
class CatalogTest {
    @Autowired TestRestTemplate http;

    @Test
    void listProjectAndSearch() {
        var page = http.getForObject("/ecommerce?size=2&sort=id,asc", JsonNode.class);
        assertThat(page.at("/page/totalElements").asInt()).isEqualTo(5);
        assertThat(page.at("/_embedded/articles/0/desc").asText()).isEqualTo("Article_1");
        var item = http.getForObject("/ecommerce/1", JsonNode.class);
        assertThat(item.path("description").asText()).isEqualTo("Article_1");
        var dto = http.getForObject("/ecommerce/1?projection=articleDTO", JsonNode.class);
        assertThat(dto.path("cat").asText()).isEqualTo("CATEGORIE_1");
        assertThat(dto.path("quant").asDouble()).isEqualTo(10);
        var result = http.getForObject("/ecommerce/search/byCategorie?categorie=CATEGORIE_1", JsonNode.class);
        assertThat(result.at("/_embedded/articles").size()).isEqualTo(2);
    }

    @Test
    void createAssociateUpdateAndDelete() {
        URI category = http.postForLocation("/categories", Map.of("categorie", "TEST"));
        URI item = http.postForLocation("/ecommerce", Map.of("description", "Clavier", "price", 150, "quantity", 4));
        assertThat(category).isNotNull();
        assertThat(item).isNotNull();
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/uri-list"));
        var link = http.exchange(item + "/categorie", HttpMethod.PUT,
                new HttpEntity<>(category.toString(), headers), String.class);
        assertThat(link.getStatusCode().is2xxSuccessful()).isTrue();
        var dto = http.getForObject(item + "?projection=articleDTO", JsonNode.class);
        assertThat(dto.path("cat").asText()).isEqualTo("TEST");
        http.put(category, Map.of("categorie", "ACCESSOIRES"));
        assertThat(http.getForObject(item + "/categorie", JsonNode.class).path("categorie").asText())
                .isEqualTo("ACCESSOIRES");
        http.delete(item);
        http.delete(category);
        assertThat(http.getForEntity(item, String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(http.getForEntity(category, String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void documentCatalogAndKeepBankRepositoriesPrivate() {
        var paths = http.getForObject("/api-docs", JsonNode.class).path("paths");
        assertThat(paths.has("/ecommerce")).isTrue();
        assertThat(paths.has("/categories")).isTrue();
        assertThat(paths.path("/ecommerce/{id}/categorie").has("put")).isTrue();
        assertThat(http.getForObject("/api-docs.yaml", String.class)).contains("openapi:");
        assertThat(http.getForObject("/docs-ui", String.class)).contains("swagger-ui");
        for (String path : new String[]{"/accounts", "/customers", "/entries"}) {
            assertThat(paths.has(path)).isFalse();
            assertThat(http.getForEntity(path, String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }
}
