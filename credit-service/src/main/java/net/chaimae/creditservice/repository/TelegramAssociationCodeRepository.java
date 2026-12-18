package net.chaimae.creditservice.repository;

import net.chaimae.creditservice.entities.TelegramAssociationCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TelegramAssociationCodeRepository extends JpaRepository<TelegramAssociationCode, Long> {

    Optional<TelegramAssociationCode> findByCode(String code);

    List<TelegramAssociationCode> findByCustomerIdAndUsedAtIsNull(Long customerId);
}
