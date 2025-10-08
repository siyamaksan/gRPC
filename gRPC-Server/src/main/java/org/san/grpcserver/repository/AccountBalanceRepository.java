package org.san.grpcserver.repository;

import java.util.Optional;
import org.san.grpcserver.domain.AccountBalance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AccountBalanceRepository extends JpaRepository<AccountBalance, String> {
  Optional<AccountBalance> findByAccountId(String accountId);
}


