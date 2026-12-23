package ma.bank;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class Bank {
    private final Customers customers;
    private final Accounts accounts;
    private final Entries entries;

    public record NewCustomer(String identityRef, String username, String firstname, String lastname) {}
    public record Opening(String rib, String customerIdentityRef, BigDecimal amount) {}
    public record Transfer(String ribFrom, String ribTo, BigDecimal amount, String username) {}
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
        return customers.findById(identity).orElseThrow(() -> new IllegalArgumentException("Client inconnu"));
    }

    public Account account(String rib) {
        required(rib);
        return accounts.findById(rib).orElseThrow(() -> new IllegalArgumentException("Compte inconnu"));
    }

    public Customer create(NewCustomer dto) {
        required(dto.identityRef, dto.username, dto.firstname, dto.lastname);
        check(!customers.existsById(dto.identityRef) && customers.findByUsername(dto.username).isEmpty(),
                "Identité ou nom d'utilisateur déjà utilisé");
        return customers.save(new Customer(dto.identityRef, dto.username, dto.firstname, dto.lastname));
    }

    public Account open(Opening dto) {
        required(dto.rib);
        check(!accounts.existsById(dto.rib), "RIB déjà utilisé");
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

    private Entry post(Account a, Customer actor, Entry.Kind kind, BigDecimal amount) {
        check(a.accountStatus == Account.Status.OPENED, "Compte bloqué ou fermé");
        check(amount.signum() > 0, "Montant strictement positif requis");
        BigDecimal balance = kind == Entry.Kind.CREDIT ? a.amount.add(amount) : a.amount.subtract(amount);
        check(balance.signum() >= 0, "Solde insuffisant");
        a.amount = money(balance);
        return entries.save(new Entry(a, actor, kind, amount));
    }

    public Receipt transfer(Transfer dto) {
        Account from = account(dto.ribFrom);
        Account to = account(dto.ribTo);
        check(!from.rib.equals(to.rib), "Les comptes doivent être différents");
        Customer actor = customers.findByUsername(dto.username)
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

    public List<Entry> history(String rib, LocalDate from, LocalDate to) {
        check(from == null || to == null || !from.isAfter(to), "Intervalle invalide");
        return entries.findByBankAccountOrderById(account(rib)).stream()
                .filter(e -> from == null || !e.createdAt.toLocalDate().isBefore(from))
                .filter(e -> to == null || !e.createdAt.toLocalDate().isAfter(to)).toList();
    }
}
