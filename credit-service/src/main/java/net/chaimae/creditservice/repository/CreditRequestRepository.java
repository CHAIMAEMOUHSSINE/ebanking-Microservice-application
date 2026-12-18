package net.chaimae.creditservice.repository;

import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    List<CreditRequest> findAllByOrderByCreatedAtDescIdDesc();

    List<CreditRequest> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId);

    List<CreditRequest> findByStatusOrderByCreatedAtDescIdDesc(CreditStatus status);

    List<CreditRequest> findByCustomerIdAndStatusOrderByCreatedAtDescIdDesc(Long customerId, CreditStatus status);

    Optional<CreditRequest> findByReference(String reference);
}
