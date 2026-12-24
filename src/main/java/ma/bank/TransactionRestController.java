package ma.bank;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ma.bank.BankViews.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rest/transaction")
@RequiredArgsConstructor
public class TransactionRestController {
    private final Bank bank;

    @PostMapping("/create")
    @ResponseStatus(HttpStatus.CREATED)
    public TransferResult addWirerTransfer(@Valid @RequestBody Bank.Transfer dto) {
        return new TransferResult(bank.transfer(dto));
    }

    @GetMapping
    public List<MovementInfo> getTransactions(@RequestParam String rib,
            @RequestParam(required = false) String dateFrom, @RequestParam(required = false) String dateTo) {
        return bank.history(rib, dateFrom, dateTo).stream().map(MovementInfo::new).toList();
    }
}
