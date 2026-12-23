package ma.bank;

import graphql.GraphQLError;
import lombok.RequiredArgsConstructor;
import org.springframework.graphql.data.method.annotation.*;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.stereotype.Controller;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class BankGraphql {
    private final Bank bank;

    @QueryMapping
    List<Customer> customers() { return bank.customers(); }

    @QueryMapping
    Customer customerByIdentity(@Argument String identity) { return bank.customer(identity); }

    @QueryMapping
    List<Account> bankAccounts() { return bank.accounts(); }

    @SchemaMapping(typeName = "CustomerDto", field = "bankAccounts")
    List<Account> accountsOf(Customer customer) { return bank.accounts(customer); }

    @QueryMapping
    Account bankAccountByRib(@Argument String rib) { return bank.account(rib); }

    @QueryMapping
    List<Entry> getTransactions(@Argument String rib, @Argument String dateFrom, @Argument String dateTo) {
        return bank.history(rib, date(dateFrom), date(dateTo));
    }

    private LocalDate date(String value) {
        if (value == null) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Date attendue au format AAAA-MM-JJ");
        }
    }

    @MutationMapping
    Customer createCustomer(@Argument Bank.NewCustomer dto) { return bank.create(dto); }

    @MutationMapping
    Account addBankAccount(@Argument Bank.Opening dto) { return bank.open(dto); }

    @MutationMapping
    Bank.Receipt addWirerTransfer(@Argument Bank.Transfer dto) { return bank.transfer(dto); }

    @GraphQlExceptionHandler
    GraphQLError invalid(IllegalArgumentException ex) {
        return GraphQLError.newError().errorType(ErrorType.BAD_REQUEST).message(ex.getMessage()).build();
    }
}
