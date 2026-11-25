package com.skillswap.repository;
import com.skillswap.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ChatMessageRepository extends JpaRepository<ChatMessage,Long> {
    List<ChatMessage> findBySenderIdAndReceiverIdOrSenderIdAndReceiverIdOrderBySentAtAsc(
        Long sender1, Long receiver1, Long sender2, Long receiver2);
    List<ChatMessage> findBySenderIdOrReceiverIdOrderBySentAtDescIdDesc(Long senderId, Long receiverId);
    long countBySenderIdAndReceiverIdAndReadFalse(Long senderId, Long receiverId);
}
