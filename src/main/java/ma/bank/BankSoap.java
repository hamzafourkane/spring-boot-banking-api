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

    public static class CustomerView {
        public String identityRef, username, firstname, lastname;

        public CustomerView() {}

        CustomerView(Customer c) {
            identityRef = c.identityRef;
            username = c.username;
            firstname = c.firstname;
            lastname = c.lastname;
        }
    }

    public static class TransactionView {
        public String rib, username, createdAt, transactionType;
        public BigDecimal amount;

        public TransactionView() {}

        TransactionView(Entry e) {
            rib = e.bankAccount.rib;
            username = e.user.username;
            amount = e.amount;
            createdAt = e.createdAt.toString();
            transactionType = e.transactionType.name();
        }
    }

    public static class TransferView {
        public String message;
        public TransactionView transactionFrom, transactionTo;

        public TransferView() {}

        TransferView(Bank.Receipt receipt) {
            message = receipt.message();
            transactionFrom = new TransactionView(receipt.transactionFrom());
            transactionTo = new TransactionView(receipt.transactionTo());
        }
    }

    @WebMethod
    public List<CustomerView> customers() {
        return bank.customers().stream().map(CustomerView::new).toList();
    }

    @WebMethod
    public CustomerView customerByIdentity(@WebParam(name = "identity") String identity) {
        return new CustomerView(bank.customer(identity));
    }

    @WebMethod
    public CustomerView createCustomer(@WebParam(name = "customer") CustomerView dto) {
        if (dto == null) throw new WebServiceException("Client obligatoire");
        return new CustomerView(bank.create(new Bank.NewCustomer(dto.identityRef, dto.username,
                dto.firstname, dto.lastname)));
    }

    @WebMethod
    public CustomerView updateCustomer(@WebParam(name = "identityRef") String identity,
                                       @WebParam(name = "customer") CustomerView dto) {
        if (dto == null) throw new WebServiceException("Client obligatoire");
        return new CustomerView(bank.update(identity, new Bank.Update(dto.username, dto.firstname, dto.lastname)));
    }

    @WebMethod
    public String deleteCustomer(@WebParam(name = "identityRef") String identity) {
        return bank.deleteCustomer(identity);
    }

    @WebMethod
    public List<AccountView> bankAccounts() { return listAccounts(); }

    @WebMethod
    public AccountView bankAccountByRib(@WebParam(name = "rib") String rib) { return getAccount(rib); }

    @WebMethod
    public AccountView createBankAccount(@WebParam(name = "rib") String rib,
                                         @WebParam(name = "customerIdentityRef") String identity,
                                         @WebParam(name = "amount") BigDecimal amount) {
        return createAccount(rib, identity, amount);
    }

    @WebMethod
    public TransferView createWirerTransfer(@WebParam(name = "ribFrom") String from,
                                            @WebParam(name = "ribTo") String to,
                                            @WebParam(name = "amount") BigDecimal amount,
                                            @WebParam(name = "username") String username) {
        return new TransferView(bank.transfer(new Bank.Transfer(from, to, amount, username)));
    }

    @WebMethod
    public List<TransactionView> getTransactions(@WebParam(name = "rib") String rib,
                                                  @WebParam(name = "dateFrom") String from,
                                                  @WebParam(name = "dateTo") String to) {
        return bank.history(rib, from, to).stream().map(TransactionView::new).toList();
    }
}
