package com.gameagent.repository;

import com.gameagent.entity.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 对话Repository
 */
@Repository
public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    
    Page<Conversation> findByUserId(Long userId, Pageable pageable);
    
    Page<Conversation> findByUserIdAndGameId(Long userId, Long gameId, Pageable pageable);
    
    Page<Conversation> findByUserIdAndGameIdAndStatus(Long userId, Long gameId, Integer status, Pageable pageable);
    
    Optional<Conversation> findByIdAndUserId(Long id, Long userId);
    
    @Query("SELECT c FROM Conversation c WHERE c.userId = :userId AND c.status = 1 ORDER BY c.updatedAt DESC")
    Page<Conversation> findActiveByUserId(@Param("userId") Long userId, Pageable pageable);
    
    @Modifying
    @Query("UPDATE Conversation c SET c.messageCount = c.messageCount + 1 WHERE c.id = :conversationId")
    int incrementMessageCount(@Param("conversationId") Long conversationId);
    
    @Modifying
    @Query("UPDATE Conversation c SET c.summary = :summary WHERE c.id = :conversationId")
    int updateSummary(@Param("conversationId") Long conversationId, @Param("summary") String summary);

    long countByUserId(Long userId);
    
    List<Conversation> findByUserIdOrderByUpdatedAtDesc(Long userId, Pageable pageable);
}
