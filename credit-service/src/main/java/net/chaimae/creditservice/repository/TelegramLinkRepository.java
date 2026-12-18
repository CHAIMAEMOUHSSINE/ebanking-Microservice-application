package net.chaimae.creditservice.repository;

import net.chaimae.creditservice.entities.TelegramLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {

    Optional<TelegramLink> findByTelegramUserId(Long telegramUserId);

    Optional<TelegramLink> findByCustomerId(Long customerId);

    void deleteByTelegramUserId(Long telegramUserId);

    void deleteByCustomerId(Long customerId);
}
