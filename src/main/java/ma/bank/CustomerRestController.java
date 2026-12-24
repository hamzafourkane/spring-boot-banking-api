package ma.bank;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.bank.BankViews.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rest/customer")
@RequiredArgsConstructor
public class CustomerRestController {
    private final Bank bank;

    @GetMapping("/all")
    public List<Client> customers() {
        return bank.customers().stream().map(Client::new).toList();
    }

    @GetMapping
    public Client customerByIdentity(@RequestParam String identity) {
        return new Client(bank.customer(identity));
    }

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public Client createCustomer(@Valid @RequestBody Bank.NewCustomer dto) {
        return new Client(bank.create(dto));
    }

    @PutMapping("/update/{identityRef}")
    public Client updateCustomer(@PathVariable String identityRef, @Valid @RequestBody Bank.Update dto) {
        return new Client(bank.update(identityRef, dto));
    }

    @DeleteMapping("/delete/{identityRef}")
    public String deleteCustomer(@PathVariable String identityRef) {
        return bank.deleteCustomer(identityRef);
    }
}
