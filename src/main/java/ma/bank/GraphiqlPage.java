package ma.bank;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class GraphiqlPage {
    @GetMapping({"/graphiql", "/graphiql/"})
    String editor() {
        return "forward:/graphiql.html";
    }
}
