package ma.bank;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import ma.bank.connector.BankServiceGrpc;
import ma.bank.connector.Contract.*;
import java.math.BigDecimal;
import java.util.function.Supplier;

final class BankServiceConnector extends BankServiceGrpc.BankServiceImplBase {
    private final Bank bank;

    BankServiceConnector(Bank bank) { this.bank = bank; }

    private static <T> void respond(StreamObserver<T> out, Supplier<T> action) {
        try {
            out.onNext(action.get());
            out.onCompleted();
        } catch (IllegalArgumentException ex) {
            out.onError(Status.INVALID_ARGUMENT.withDescription(ex.getMessage()).asRuntimeException());
        } catch (RuntimeException ex) {
            out.onError(Status.INTERNAL.withDescription("Échec de l'opération").asRuntimeException());
        }
    }

    private static CustomerDTO client(Customer c) {
        return CustomerDTO.newBuilder().setId(c.id).setUsername(c.username).setIdentityRef(c.identityRef)
                .setFirstname(c.firstname).setLastname(c.lastname).build();
    }

    private static BankAccountDto account(Account a) {
        return BankAccountDto.newBuilder().setId(a.id).setRib(a.rib).setAmount(a.amount.doubleValue())
                .setAccountStatus(a.accountStatus.name()).setCreatedAt(a.createdAt.toString())
                .setCustomer(client(a.customer)).build();
    }

    private static TransactionDto movement(Entry e) {
        return TransactionDto.newBuilder().setTransactionType(e.transactionType.name())
                .setCreatedAt(e.createdAt.toString()).setAmount(e.amount.doubleValue())
                .setBankAccount(account(e.bankAccount)).setUser(UserDto.newBuilder()
                        .setUsername(e.user.username).setFirstname(e.user.firstname).setLastname(e.user.lastname))
                .build();
    }

    @Override
    public void customers(CustomersRequest req, StreamObserver<CustomersResponse> out) {
        respond(out, () -> CustomersResponse.newBuilder().addAllCustomers(bank.customers().stream()
                .map(BankServiceConnector::client).toList()).build());
    }

    @Override
    public void customerByIdentity(CustomerByIdentityRequest req, StreamObserver<CustomerByIdentityResponse> out) {
        respond(out, () -> CustomerByIdentityResponse.newBuilder()
                .setCustomer(client(bank.customer(req.getIdentityRef()))).build());
    }

    @Override
    public void createCustomer(CreateCustomerRequest req, StreamObserver<CreateCustomerResponse> out) {
        respond(out, () -> CreateCustomerResponse.newBuilder().setMessage("Client créé")
                .setCustomer(client(bank.create(new Bank.NewCustomer(req.getIdentityRef(), req.getUsername(),
                        req.getFirstname(), req.getLastname())))).build());
    }

    @Override
    public void updateCustomer(UpdateCustomerRequest req, StreamObserver<UpdateCustomerResponse> out) {
        respond(out, () -> {
            var dto = req.getUpdatedCustomer();
            var updated = bank.update(req.getIdentityRef(), new Bank.Update(dto.getUsername(),
                    dto.getFirstname(), dto.getLastname()));
            return UpdateCustomerResponse.newBuilder().setCustomer(client(updated)).setMessage("Client modifié").build();
        });
    }

    @Override
    public void deleteCustomer(DeleteCustomerRequest req, StreamObserver<DeleteCustomerResponse> out) {
        respond(out, () -> DeleteCustomerResponse.newBuilder()
                .setMessage(bank.deleteCustomer(req.getIdentityRef())).build());
    }

    @Override
    public void bankAccounts(BankAccountsRequest req, StreamObserver<BankAccountsResponse> out) {
        respond(out, () -> BankAccountsResponse.newBuilder().addAllBankAccount(bank.accounts().stream()
                .map(BankServiceConnector::account).toList()).build());
    }

    @Override
    public void bankAccountByRib(BankAccountByRibRequest req, StreamObserver<BankAccountByRibResponse> out) {
        respond(out, () -> BankAccountByRibResponse.newBuilder()
                .setBankAccount(account(bank.account(req.getRib()))).build());
    }

    @Override
    public void addBankAccount(AddBankAccountRequest req, StreamObserver<AddBankAccountResponse> out) {
        respond(out, () -> AddBankAccountResponse.newBuilder().setMessage("Compte créé")
                .setBankAccount(account(bank.open(new Bank.Opening(req.getRib(), req.getCustomerIdentityRef(),
                        BigDecimal.valueOf(req.getAmount()))))).build());
    }

    @Override
    public void addWirerTransfer(AddWirerTransferRequest req, StreamObserver<AddWirerTransferResponse> out) {
        respond(out, () -> {
            var receipt = bank.transfer(new Bank.Transfer(req.getRibFrom(), req.getRibTo(),
                    BigDecimal.valueOf(req.getAmount()), req.getUsername()));
            return AddWirerTransferResponse.newBuilder().setMessage(receipt.message())
                    .setTransactionFrom(movement(receipt.transactionFrom()))
                    .setTransactionTo(movement(receipt.transactionTo())).build();
        });
    }

    @Override
    public void getTransactions(GetTransactionsRequest req, StreamObserver<GetTransactionsResponse> out) {
        respond(out, () -> GetTransactionsResponse.newBuilder().addAllTransaction(
                bank.history(req.getRib(), req.getDateFrom(), req.getDateTo()).stream()
                        .map(BankServiceConnector::movement).toList()).build());
    }
}
