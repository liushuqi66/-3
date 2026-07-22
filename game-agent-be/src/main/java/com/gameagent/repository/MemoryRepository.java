package com.gameagent.repository;

import com.gameagent.entity.Memory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 记忆仓库
 */
@Repository
public interface MemoryRepository extends MongoRepository<Memory, String> {
    
    List<Memory> findByUserId(Long userId);
    List<Memory> findByConversationId(Long conversationId);
    List<Memory> findByUserIdAndConversationIdOrderByCreatedAtDesc(Long userId, Long conversationId);
    
    @Query("{ 'userId': ?0, 'enabled': 1 }")
    List<Memory> findActiveByUserId(Long userId);
    
    List<Memory> findByUserIdAndConversationIdAndMemoryType(Long userId, Long conversationId, String memoryType);
    
    List<Memory> findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
            Long userId, Long conversationId, int status, Pageable pageable);
    
    List<Memory> findByUserIdAndContentContaining(Long userId, String content, Pageable pageable);
    
    void deleteByConversationId(Long conversationId);
}
