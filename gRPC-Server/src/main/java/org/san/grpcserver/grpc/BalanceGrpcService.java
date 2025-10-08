package org.san.grpcserver.grpc;

import io.grpc.stub.StreamObserver;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import net.devh.boot.grpc.server.service.GrpcService;
import org.san.grpcserver.domain.AccountBalance;
import org.san.grpcserver.domain.BalanceHistory;
import org.san.grpcserver.repository.AccountBalanceRepository;
import org.san.grpcserver.repository.BalanceHistoryRepository;
import org.san.proto.balance.BalanceHistoryItem;
import org.san.proto.balance.BalanceHistoryRequest;
import org.san.proto.balance.BalanceRequest;
import org.san.proto.balance.BalanceResponse;
import org.san.proto.balance.BalanceServiceGrpc;
import org.san.proto.balance.CheckBalanceRequest;
import org.san.proto.balance.CheckBalanceResponse;
import org.san.proto.balance.TransactionType;
import org.san.proto.balance.UpdateBalanceRequest;
import org.san.proto.balance.UpdateBalanceResponse;
import org.springframework.transaction.annotation.Transactional;

@GrpcService
public class BalanceGrpcService extends BalanceServiceGrpc.BalanceServiceImplBase {

  private final AccountBalanceRepository accountBalanceRepository;
  private final BalanceHistoryRepository balanceHistoryRepository;

  public BalanceGrpcService(AccountBalanceRepository accountBalanceRepository,
      BalanceHistoryRepository balanceHistoryRepository) {
    this.accountBalanceRepository = accountBalanceRepository;
    this.balanceHistoryRepository = balanceHistoryRepository;
  }

  @Override
  public void getBalance(BalanceRequest request, StreamObserver<BalanceResponse> responseObserver) {
    BigDecimal balance = accountBalanceRepository.findById(request.getAccountId())
        .map(AccountBalance::getBalance)
        .orElse(BigDecimal.ZERO);
    responseObserver.onNext(BalanceResponse.newBuilder().setBalance(balance.toPlainString()).build());
    responseObserver.onCompleted();
  }

  @Override
  @Transactional
  public void updateBalance(UpdateBalanceRequest request,
      StreamObserver<UpdateBalanceResponse> responseObserver) {
    String accountId = request.getAccountId();
    BigDecimal amount = new BigDecimal(request.getAmount());
    AccountBalance account = accountBalanceRepository.findById(accountId)
        .orElse(new AccountBalance(accountId, BigDecimal.ZERO));

    if (request.getTransactionType() == TransactionType.WITHDRAW &&
        account.getBalance().compareTo(amount) < 0) {
      responseObserver.onNext(UpdateBalanceResponse.newBuilder()
          .setSuccess(false)
          .setMessage("Insufficient funds").build());
      responseObserver.onCompleted();
      return;
    }

    BigDecimal newBalance = request.getTransactionType() == TransactionType.DEPOSIT
        ? account.getBalance().add(amount)
        : account.getBalance().subtract(amount);
    account.setBalance(newBalance);
    accountBalanceRepository.save(account);

    BalanceHistory history = new BalanceHistory();
    history.setTransactionId(request.getTransactionId());
    history.setAccountId(accountId);
    history.setAmount(amount);
    history.setType(request.getTransactionType().name());
    history.setAppliedAt(OffsetDateTime.now());
    balanceHistoryRepository.save(history);

    responseObserver.onNext(UpdateBalanceResponse.newBuilder()
        .setSuccess(true)
        .setMessage("Balance updated").build());
    responseObserver.onCompleted();
  }

  @Override
  public void checkSufficientBalance(CheckBalanceRequest request,
      StreamObserver<CheckBalanceResponse> responseObserver) {
    BigDecimal amount = new BigDecimal(request.getAmount());
    BigDecimal balance = accountBalanceRepository.findById(request.getAccountId())
        .map(AccountBalance::getBalance)
        .orElse(BigDecimal.ZERO);
    boolean sufficient = balance.compareTo(amount) >= 0;
    responseObserver.onNext(CheckBalanceResponse.newBuilder().setSufficient(sufficient).build());
    responseObserver.onCompleted();
  }

  @Override
  public void getBalanceHistory(BalanceHistoryRequest request,
      StreamObserver<BalanceHistoryItem> responseObserver) {
    balanceHistoryRepository
        .findTop100ByAccountIdOrderByAppliedAtDesc(request.getAccountId())
        .limit(request.getLimit() > 0 ? request.getLimit() : 100)
        .forEach(h -> responseObserver.onNext(BalanceHistoryItem.newBuilder()
            .setTransactionId(h.getTransactionId())
            .setAmount(h.getAmount().toPlainString())
            .setTransactionType(TransactionType.valueOf(h.getType()))
            .setAppliedAt(h.getAppliedAt().toString())
            .build()));
    responseObserver.onCompleted();
  }
}


