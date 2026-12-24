package ma.bank;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@Hidden
class SoapAlias {
    @RequestMapping(path = "/api/soap/BankService", method = {RequestMethod.GET, RequestMethod.POST})
    String service() { return "forward:/soap/bank"; }
}
