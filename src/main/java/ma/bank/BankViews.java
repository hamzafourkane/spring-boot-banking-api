package ma.bank;

import java.math.BigDecimal;
import java.time.LocalDateTime;

final class BankViews {
    record Client(Long id, String identityRef, String username, String firstname, String lastname) {
        Client(Customer c) { this(c.id, c.identityRef, c.username, c.firstname, c.lastname); }
    }

    record AccountInfo(Long id, String rib, BigDecimal amount, LocalDateTime createdAt,
                       Account.Status accountStatus, Client customer) {
        AccountInfo(Account a) {
            this(a.id, a.rib, a.amount, a.createdAt, a.accountStatus, new Client(a.customer));
        }
    }

    record MovementInfo(LocalDateTime createdAt, Entry.Kind transactionType, BigDecimal amount,
                        AccountInfo bankAccount, String username) {
        MovementInfo(Entry e) {
            this(e.createdAt, e.transactionType, e.amount, new AccountInfo(e.bankAccount), e.user.username);
        }
    }

    record TransferResult(String message, MovementInfo transactionFrom, MovementInfo transactionTo) {
        TransferResult(Bank.Receipt r) {
            this(r.message(), new MovementInfo(r.transactionFrom()), new MovementInfo(r.transactionTo()));
        }
    }
}
