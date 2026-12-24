package ma.bank;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class Bank {
    private final Users users;
    private final Customers customers;
    private final Accounts accounts;
    private final Entries entries;

    public record NewCustomer(@NotBlank String identityRef, @NotBlank String username,
                              @NotBlank String firstname, @NotBlank String lastname) {}
    public record Update(@NotBlank String username, @NotBlank String firstname, @NotBlank String lastname) {}
    public record Opening(@NotBlank String rib, @NotBlank String customerIdentityRef,
                          @NotNull @PositiveOrZero BigDecimal amount) {}
    public record Transfer(@NotBlank String ribFrom, @NotBlank String ribTo,
                           @NotNull @Positive BigDecimal amount, @NotBlank String username) {}
    public record Receipt(String message, Entry transactionFrom, Entry transactionTo) {}

    static void check(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    static void required(String... values) {
        for (String value : values)
            check(value != null && !value.isBlank() && value.length() <= 255, "Champ vide ou trop long");
    }

    static BigDecimal money(BigDecimal amount) {
        check(amount != null && amount.signum() >= 0 && amount.stripTrailingZeros().scale() <= 2
                && amount.compareTo(BigDecimal.TEN.pow(16)) < 0, "Montant invalide");
        return amount.setScale(2);
    }

    public List<Customer> customers() { return customers.findAll(); }
    public List<Account> accounts() { return accounts.findAll(); }
    public List<Account> accounts(Customer owner) { return accounts.findByCustomer(owner); }

    public Customer customer(String identity) {
        required(identity);
        return customers.findByIdentityRef(identity).orElseThrow(() -> new IllegalArgumentException("Client inconnu"));
    }

    public Account account(String rib) {
        required(rib);
        return accounts.findByRib(rib).orElseThrow(() -> new IllegalArgumentException("Compte inconnu"));
    }

    public Customer create(NewCustomer dto) {
        required(dto.identityRef, dto.username, dto.firstname, dto.lastname);
        check(customers.findByIdentityRef(dto.identityRef).isEmpty() && users.findByUsername(dto.username).isEmpty(),
                "Identité ou nom d'utilisateur déjà utilisé");
        return customers.save(new Customer(dto.identityRef, dto.username, dto.firstname, dto.lastname));
    }

    public Customer update(String identity, Update dto) {
        Customer c = customer(identity);
        required(dto.username, dto.firstname, dto.lastname);
        check(c.username.equals(dto.username) || users.findByUsername(dto.username).isEmpty(),
                "Nom d'utilisateur déjà utilisé");
        c.username = dto.username;
        c.firstname = dto.firstname;
        c.lastname = dto.lastname;
        return c;
    }

    public String deleteCustomer(String identity) {
        Customer c = customer(identity);
        check(accounts.findByCustomer(c).isEmpty() && !entries.existsByUser(c),
                "Ce client possède un compte ou un historique");
        customers.delete(c);
        return "Client supprimé";
    }

    public Account open(Opening dto) {
        required(dto.rib);
        check(accounts.findByRib(dto.rib).isEmpty(), "RIB déjà utilisé");
        return accounts.save(new Account(dto.rib, customer(dto.customerIdentityRef), money(dto.amount)));
    }

    public Account changeStatus(String rib, Account.Status status) {
        Account a = account(rib);
        check(status != null && a.accountStatus != Account.Status.CLOSED, "Statut invalide ou compte fermé");
        check(status != Account.Status.CLOSED || a.amount.signum() == 0, "Solde non nul");
        a.accountStatus = status;
        return a;
    }

    public void delete(String rib) {
        Account a = account(rib);
        check(a.amount.signum() == 0 && !entries.existsByBankAccount(a), "Compte non vide ou avec historique");
        accounts.delete(a);
    }

    private Entry post(Account a, User actor, Entry.Kind kind, BigDecimal amount) {
        check(a.accountStatus == Account.Status.OPENED, "Compte bloqué ou fermé");
        check(amount.signum() > 0, "Montant strictement positif requis");
        BigDecimal balance = kind == Entry.Kind.CREDIT ? a.amount.add(amount) : a.amount.subtract(amount);
        check(balance.signum() > 0, "Solde insuffisant");
        a.amount = money(balance);
        return entries.save(new Entry(a, actor, kind, amount));
    }

    public Receipt transfer(Transfer dto) {
        Account from = account(dto.ribFrom);
        Account to = account(dto.ribTo);
        check(!from.rib.equals(to.rib), "Les comptes doivent être différents");
        User actor = users.findByUsername(dto.username)
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur inconnu"));
        BigDecimal amount = money(dto.amount);
        return new Receipt("Virement effectué", post(from, actor, Entry.Kind.DEBIT, amount),
                post(to, actor, Entry.Kind.CREDIT, amount));
    }

    public Account deposit(String rib, List<Long> cents) {
        Account a = account(rib);
        for (long value : cents) post(a, a.customer, Entry.Kind.CREDIT, BigDecimal.valueOf(value, 2));
        return a;
    }

    private LocalDate date(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Date attendue au format AAAA-MM-JJ");
        }
    }

    public List<Entry> history(String rib, String dateFrom, String dateTo) {
        LocalDate from = date(dateFrom);
        LocalDate to = date(dateTo);
        check(from == null || to == null || !from.isAfter(to), "Intervalle invalide");
        return entries.findByBankAccountOrderById(account(rib)).stream()
                .filter(e -> from == null || !e.createdAt.toLocalDate().isBefore(from))
                .filter(e -> to == null || !e.createdAt.toLocalDate().isAfter(to)).toList();
    }
}
