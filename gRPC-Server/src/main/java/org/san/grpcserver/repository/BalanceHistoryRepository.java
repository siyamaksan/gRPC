package org.san.grpcserver.repository;

import java.util.stream.Stream;
import org.san.grpcserver.domain.BalanceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BalanceHistoryRepository extends JpaRepository<BalanceHistory, String> {
  Stream<BalanceHistory> findTop100ByAccountIdOrderByAppliedAtDesc(String accountId);
}


