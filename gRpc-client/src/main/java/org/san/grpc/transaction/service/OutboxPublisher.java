package org.san.grpc.transaction.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.san.grpc.transaction.domain.OutboxEvent;
import org.san.grpc.transaction.repository.OutboxEventRepository;
import org.san.proto.balance.BalanceServiceGrpc;
import org.san.proto.balance.TransactionType;
import org.san.proto.balance.UpdateBalanceRequest;
import org.san.proto.balance.UpdateBalanceResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxPublisher {

  private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

  private final OutboxEventRepository outboxEventRepository;
  private final ObjectMapper objectMapper = new ObjectMapper();

  @GrpcClient("balance-service")
  private BalanceServiceGrpc.BalanceServiceBlockingStub balanceStub;

  public OutboxPublisher(OutboxEventRepository outboxEventRepository) {
    this.outboxEventRepository = outboxEventRepository;
  }

  @Scheduled(fixedDelay = 1000)
  @Transactional
  public void publish() {
    List<OutboxEvent> events = outboxEventRepository
        .findTop50ByStatusOrderByCreatedAtAsc(OutboxEvent.Status.NEW);
    for (OutboxEvent event : events) {
      try {
        JsonNode root = objectMapper.readTree(event.getPayload());
        String transactionId = root.get("transactionId").asText();
        String accountId = root.get("accountId").asText();
        String amount = root.get("amount").asText();
        String type = root.get("type").asText();

        UpdateBalanceRequest req = UpdateBalanceRequest.newBuilder()
            .setTransactionId(transactionId)
            .setAccountId(accountId)
            .setAmount(new BigDecimal(amount).toPlainString())
            .setTransactionType(TransactionType.valueOf(type))
            .build();

        UpdateBalanceResponse res = balanceStub.updateBalance(req);
        if (res.getSuccess()) {
          event.setStatus(OutboxEvent.Status.SENT);
          event.setLastError(null);
        } else {
          event.setStatus(OutboxEvent.Status.FAILED);
          event.setLastError(res.getMessage());
        }
      } catch (Exception ex) {
        log.error("Failed to publish outbox event {}", event.getId(), ex);
        event.setStatus(OutboxEvent.Status.FAILED);
        event.setLastError(ex.getMessage());
      }
    }
  }
}


