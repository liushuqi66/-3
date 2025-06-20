package com.gameagent.repository;

import com.gameagent.entity.DocumentChunk;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 文档分块Repository
 */
@Repository
public interface DocumentChunkRepository extends MongoRepository<DocumentChunk, String> {
    
    List<DocumentChunk> findByDocumentId(Long documentId);
    
    Optional<DocumentChunk> findByDocumentIdAndChunkIndex(Long documentId, Integer chunkIndex);
    
    @Query("{ 'gameId': ?0, 'content': { $regex: ?1 } }")
    Page<DocumentChunk> searchByKeyword(Long gameId, String keyword, Pageable pageable);
    
    void deleteByDocumentId(Long documentId);
    
    long countByDocumentId(Long documentId);
    
    List<DocumentChunk> findByGameIdAndCategory(Long gameId, String category);
}
