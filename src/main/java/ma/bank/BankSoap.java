package ma.bank;

import jakarta.jws.*;
import jakarta.xml.ws.WebServiceException;
import java.math.BigDecimal;
import java.util.List;

@WebService(serviceName = "BankService", portName = "BankPort", targetNamespace = "urn:bank")
public class BankSoap {
    private final Bank bank;

    public BankSoap(Bank bank) { this.bank = bank; }

    public static class AccountView {
        public String rib;
        public String identity;
        public BigDecimal amount;
        public String status;

        public AccountView() {}

        AccountView(Account a) {
            rib = a.rib;
            identity = a.customer.identityRef;
            amount = a.amount;
            status = a.accountStatus.name();
        }
    }

    @WebMethod
    public List<AccountView> listAccounts() {
        return bank.accounts().stream().map(AccountView::new).toList();
    }

    @WebMethod
    public AccountView getAccount(@WebParam(name = "rib") String rib) {
        return new AccountView(bank.account(rib));
    }

    @WebMethod
    public AccountView createAccount(@WebParam(name = "rib") String rib,
                                     @WebParam(name = "identity") String identity,
                                     @WebParam(name = "amount") BigDecimal amount) {
        return new AccountView(bank.open(new Bank.Opening(rib, identity, amount)));
    }

    @WebMethod
    public AccountView updateStatus(@WebParam(name = "rib") String rib,
                                    @WebParam(name = "status") String status) {
        if (status == null) throw new WebServiceException("Statut obligatoire");
        return new AccountView(bank.changeStatus(rib, Account.Status.valueOf(status)));
    }

    @WebMethod
    public void deleteAccount(@WebParam(name = "rib") String rib) {
        bank.delete(rib);
    }
}
