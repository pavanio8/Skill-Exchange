package com.skillswap.repository;

import com.skillswap.model.ExchangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExchangeRequestRepository extends JpaRepository<ExchangeRequest, Long> {
    List<ExchangeRequest> findByRequesterIdOrReceiverId(Long requesterId, Long receiverId);
}
