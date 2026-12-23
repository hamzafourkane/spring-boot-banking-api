package ma.bank;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import ma.bank.proto.*;
import java.util.*;

final class BankGrpc extends BankingGrpc.BankingImplBase {
    private final Bank bank;

    BankGrpc(Bank bank) { this.bank = bank; }

    private Snapshot snapshot(Account a) {
        return Snapshot.newBuilder().setRib(a.rib)
                .setCents(a.amount.movePointRight(2).longValueExact()).build();
    }

    private void fail(StreamObserver<?> out, RuntimeException ex) {
        Status status = ex instanceof IllegalArgumentException
                ? Status.INVALID_ARGUMENT.withDescription(ex.getMessage())
                : Status.INTERNAL.withDescription("Échec de l'opération");
        out.onError(status.asRuntimeException());
    }

    @Override
    public void balance(AccountKey key, StreamObserver<Snapshot> out) {
        try {
            out.onNext(snapshot(bank.account(key.getRib())));
            out.onCompleted();
        } catch (RuntimeException ex) { fail(out, ex); }
    }

    @Override
    public void history(AccountKey key, StreamObserver<Movement> out) {
        try {
            for (Entry e : bank.history(key.getRib(), null, null)) {
                out.onNext(Movement.newBuilder().setType(e.transactionType.name())
                        .setCents(e.amount.movePointRight(2).longValueExact())
                        .setCreatedAt(e.createdAt.toString()).build());
            }
            out.onCompleted();
        } catch (RuntimeException ex) { fail(out, ex); }
    }

    @Override
    public StreamObserver<Deposit> depositBatch(StreamObserver<Snapshot> out) {
        return deposits(out, false);
    }

    @Override
    public StreamObserver<Deposit> liveDeposits(StreamObserver<Snapshot> out) {
        return deposits(out, true);
    }

    private StreamObserver<Deposit> deposits(StreamObserver<Snapshot> out, boolean live) {
        return new StreamObserver<>() {
            private final List<Long> batch = new ArrayList<>();
            private String rib;
            private boolean done;

            public void onNext(Deposit d) {
                if (done) return;
                try {
                    if (live) {
                        out.onNext(snapshot(bank.deposit(d.getRib(), List.of(d.getCents()))));
                    } else {
                        if (rib == null) rib = d.getRib();
                        Bank.check(rib.equals(d.getRib()), "Un seul compte par lot");
                        Bank.check(batch.size() < 1000, "Limite de 1000 versements");
                        batch.add(d.getCents());
                    }
                } catch (RuntimeException ex) {
                    done = true;
                    fail(out, ex);
                }
            }

            public void onCompleted() {
                if (done) return;
                done = true;
                try {
                    if (!live) {
                        Bank.check(!batch.isEmpty(), "Lot vide");
                        out.onNext(snapshot(bank.deposit(rib, batch)));
                    }
                    out.onCompleted();
                } catch (RuntimeException ex) { fail(out, ex); }
            }

            public void onError(Throwable error) { done = true; }
        };
    }
}
