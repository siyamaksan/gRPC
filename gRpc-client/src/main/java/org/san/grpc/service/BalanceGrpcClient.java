package org.san.grpc.service;



import io.grpc.StatusRuntimeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.san.grpc.transaction.domain.TransactionType;
import org.san.proto.balance.BalanceHistoryItem;
import org.san.proto.balance.BalanceHistoryRequest;
import org.san.proto.balance.BalanceRequest;
import org.san.proto.balance.BalanceResponse;
import org.san.proto.balance.BalanceServiceGrpc;
import org.san.proto.balance.BalanceServiceGrpc.BalanceServiceBlockingStub;
import org.san.proto.balance.CheckBalanceRequest;
import org.san.proto.balance.CheckBalanceResponse;
import org.san.proto.balance.UpdateBalanceRequest;
import org.san.proto.balance.UpdateBalanceResponse;

@Service
@RequiredArgsConstructor
@Slf4j
public class BalanceGrpcClient {

  @GrpcClient("balance-service")
  private BalanceServiceBlockingStub balanceServiceStub;

  /**
   * استعلام موجودی از طریق gRPC
   */
  public BigDecimal getBalance(String accountId) {
    log.info("Calling gRPC getBalance for account: {}", accountId);

    try {
      BalanceRequest request = BalanceRequest.newBuilder()
          .setAccountId(accountId)
          .build();

      BalanceResponse response = balanceServiceStub
          .withDeadlineAfter(5, TimeUnit.SECONDS)
          .getBalance(request);

      log.info("Balance received: {}", response.getBalance());
      return new BigDecimal(response.getBalance());

    } catch (StatusRuntimeException e) {
      log.error("gRPC call failed: {}", e.getStatus());
      throw new RuntimeException("خطا در دریافت موجودی", e);
    }
  }

  /**
   * بروزرسانی موجودی از طریق gRPC (Synchronous)
   */
  public UpdateBalanceResponse updateBalance(String transactionId,
      String accountId,
      BigDecimal amount,
      TransactionType type) {
    log.info("Calling gRPC updateBalance for transaction: {}", transactionId);

    try {
      UpdateBalanceRequest request = UpdateBalanceRequest.newBuilder()
          .setTransactionId(transactionId)
          .setAccountId(accountId)
          .setAmount(amount.toString())
          .setTransactionType(mapTransactionType(type))
          .build();

      UpdateBalanceResponse response = balanceServiceStub
          .withDeadlineAfter(10, TimeUnit.SECONDS)
          .updateBalance(request);

      log.info("Balance update result: {}", response.getMessage());
      return response;

    } catch (StatusRuntimeException e) {
      log.error("gRPC updateBalance failed: {}", e.getStatus());
      throw new RuntimeException("خطا در بروزرسانی موجودی", e);
    }
  }

  /**
   * بررسی موجودی کافی
   */
  public boolean checkSufficientBalance(String accountId, BigDecimal amount) {
    log.info("Checking sufficient balance for account: {}", accountId);

    try {
      CheckBalanceRequest request = CheckBalanceRequest.newBuilder()
          .setAccountId(accountId)
          .setAmount(amount.toString())
          .build();

      CheckBalanceResponse response = balanceServiceStub
          .withDeadlineAfter(5, TimeUnit.SECONDS)
          .checkSufficientBalance(request);

      return response.getSufficient();

    } catch (StatusRuntimeException e) {
      log.error("gRPC checkBalance failed: {}", e.getStatus());
      return false;
    }
  }

  /**
   * دریافت تاریخچه تراکنش‌ها (Server Streaming)
   */
  public List<BalanceHistoryItem> getBalanceHistory(String accountId, int limit) {
    log.info("Getting balance history for account: {}", accountId);

    try {
      BalanceHistoryRequest request = BalanceHistoryRequest.newBuilder()
          .setAccountId(accountId)
          .setLimit(limit)
          .build();

      Iterator<BalanceHistoryItem> iterator = balanceServiceStub
          .withDeadlineAfter(30, TimeUnit.SECONDS)
          .getBalanceHistory(request);

      List<BalanceHistoryItem> history = new ArrayList<>();
      iterator.forEachRemaining(history::add);

      log.info("Received {} history items", history.size());
      return history;

    } catch (StatusRuntimeException e) {
      log.error("gRPC getHistory failed: {}", e.getStatus());
      throw new RuntimeException("خطا در دریافت تاریخچه", e);
    }
  }

  private org.san.proto.balance.TransactionType mapTransactionType(
      TransactionType type) {
    return type == TransactionType.DEPOSIT
        ? org.san.proto.balance.TransactionType.DEPOSIT
        : org.san.proto.balance.TransactionType.WITHDRAW;
  }
}
