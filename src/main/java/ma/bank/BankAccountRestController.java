package ma.bank;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.bank.BankViews.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rest/bank")
@RequiredArgsConstructor
public class BankAccountRestController {
    private final Bank bank;

    @GetMapping("/all")
    public List<AccountInfo> bankAccounts() {
        return bank.accounts().stream().map(AccountInfo::new).toList();
    }

    @GetMapping
    public AccountInfo bankAccountByRib(@RequestParam String rib) {
        return new AccountInfo(bank.account(rib));
    }

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountInfo addBankAccount(@Valid @RequestBody Bank.Opening dto) {
        return new AccountInfo(bank.open(dto));
    }
}
