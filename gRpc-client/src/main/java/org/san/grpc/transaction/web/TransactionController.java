package org.san.grpc.transaction.web;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.san.grpc.transaction.domain.OutboxEvent;
import org.san.grpc.transaction.domain.Transaction;
import org.san.grpc.transaction.domain.TransactionType;
import org.san.grpc.transaction.repository.OutboxEventRepository;
import org.san.grpc.transaction.repository.TransactionRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

  private final TransactionRepository transactionRepository;
  private final OutboxEventRepository outboxEventRepository;

  public TransactionController(TransactionRepository transactionRepository,
      OutboxEventRepository outboxEventRepository) {
    this.transactionRepository = transactionRepository;
    this.outboxEventRepository = outboxEventRepository;
  }

  public record CreateTransactionRequest(String accountId, String amount, String type) {}

  @PostMapping
  @Transactional
  public ResponseEntity<?> create(@RequestBody CreateTransactionRequest body) {
    Transaction tx = new Transaction();
    tx.setAccountId(body.accountId());
    tx.setAmount(new BigDecimal(body.amount()));
    tx.setType(TransactionType.valueOf(body.type().toUpperCase()));
    tx.setCreatedAt(OffsetDateTime.now());
    transactionRepository.save(tx);

    String payload = "{\"transactionId\":\"" + tx.getId() + "\"," +
        "\"accountId\":\"" + tx.getAccountId() + "\"," +
        "\"amount\":\"" + tx.getAmount().toPlainString() + "\"," +
        "\"type\":\"" + tx.getType().name() + "\"}";

    OutboxEvent event = new OutboxEvent();
    event.setAggregateType("Transaction");
    event.setAggregateId(tx.getId());
    event.setEventType("TransactionCreated");
    event.setPayload(payload);
    event.setStatus(OutboxEvent.Status.NEW);
    event.setCreatedAt(OffsetDateTime.now());
    outboxEventRepository.save(event);

    return ResponseEntity.accepted().body(tx.getId());
  }
}


