package com.animeartshop.repository;

import com.animeartshop.model.EmailLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {
    List<EmailLog> findTop300ByOrderByIdDesc();
    Optional<EmailLog> findFirstByOrderIdAndKindOrderByIdDesc(Long orderId, String kind);
    boolean existsByOrderIdAndKindAndStatusIn(Long orderId, String kind, Collection<String> statuses);
}
