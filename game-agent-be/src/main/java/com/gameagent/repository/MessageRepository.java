package com.gameagent.repository;

import com.gameagent.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 消息Repository
 */
@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {
    
    Page<Message> findByConversationIdOrderByCreatedAtDesc(Long conversationId, Pageable pageable);
    
    List<Message> findTop50ByConversationIdOrderByCreatedAtAsc(Long conversationId);
    
    List<Message> findByConversationIdOrderByCreatedAtAsc(Long conversationId);
    
    @Modifying
    @Query("DELETE FROM Message m WHERE m.conversationId = :conversationId")
    void deleteByConversationId(@Param("conversationId") Long conversationId);
    
    @Query("SELECT COUNT(m) FROM Message m WHERE m.conversationId = :conversationId")
    long countByConversationId(@Param("conversationId") Long conversationId);
    
    @Query("SELECT m FROM Message m WHERE m.conversationId = :conversationId ORDER BY m.createdAt DESC LIMIT :limit")
    List<Message> findRecentMessages(@Param("conversationId") Long conversationId, @Param("limit") int limit);

    /** 统计用户某角色的消息数（role: 1=用户, 2=AI, 3=系统） */
    @Query("SELECT COUNT(m) FROM Message m WHERE m.userId = :userId AND m.role = :role")
    long countByUserIdAndRole(@Param("userId") Long userId, @Param("role") Integer role);
}
