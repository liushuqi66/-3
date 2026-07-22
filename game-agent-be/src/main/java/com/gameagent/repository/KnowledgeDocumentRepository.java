package com.gameagent.repository;

import com.gameagent.entity.KnowledgeDocument;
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
 * 知识文档Repository
 */
@Repository
public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, Long> {
    
    Page<KnowledgeDocument> findByGameId(Long gameId, Pageable pageable);

    Page<KnowledgeDocument> findByGameIdAndCategory(Long gameId, String category, Pageable pageable);

    List<KnowledgeDocument> findByGameId(Long gameId);

    List<KnowledgeDocument> findByGameIdAndContentContainingIgnoreCase(Long gameId, String content);
    
    Optional<KnowledgeDocument> findByIdAndGameId(Long id, Long gameId);
    
    List<KnowledgeDocument> findByGameIdAndStatus(Long gameId, Integer status);
    
    List<KnowledgeDocument> findByStatus(Integer status);
    
    @Query("SELECT d FROM KnowledgeDocument d WHERE d.gameId = :gameId AND (d.title LIKE %:keyword% OR d.content LIKE %:keyword%)")
    Page<KnowledgeDocument> searchByKeyword(@Param("gameId") Long gameId, @Param("keyword") String keyword, Pageable pageable);
    
    @Modifying
    @Query("UPDATE KnowledgeDocument d SET d.status = :status WHERE d.id = :docId")
    int updateStatus(@Param("docId") Long docId, @Param("status") Integer status);
    
    long countByGameIdAndStatus(Long gameId, Integer status);

    boolean existsByGameIdAndTitle(Long gameId, String title);

    // ==================== 审核相关 ====================

    /** 查询某用户上传的文档 */
    Page<KnowledgeDocument> findByUploaderId(Long uploaderId, Pageable pageable);

    /** 查询某审核状态的文档 */
    Page<KnowledgeDocument> findByReviewStatus(Integer reviewStatus, Pageable pageable);

    /** 查询某游戏下某审核状态的文档 */
    List<KnowledgeDocument> findByGameIdAndReviewStatus(Long gameId, Integer reviewStatus);

    /** 统计待审核文档数 */
    long countByReviewStatus(Integer reviewStatus);

    /** 查询已通过审核的文档（用于知识库展示和RAG索引） */
    @Query("SELECT d FROM KnowledgeDocument d WHERE d.gameId = :gameId AND d.reviewStatus = 1 AND d.deleted = 0")
    Page<KnowledgeDocument> findApprovedByGameId(@Param("gameId") Long gameId, Pageable pageable);

    /** 查询已通过审核的文档（按分类） */
    @Query("SELECT d FROM KnowledgeDocument d WHERE d.gameId = :gameId AND d.category = :category AND d.reviewStatus = 1 AND d.deleted = 0")
    Page<KnowledgeDocument> findApprovedByGameIdAndCategory(@Param("gameId") Long gameId, @Param("category") String category, Pageable pageable);

    /** 关键词搜索已通过审核的文档 */
    @Query("SELECT d FROM KnowledgeDocument d WHERE d.gameId = :gameId AND d.reviewStatus = 1 AND d.deleted = 0 AND (d.title LIKE %:keyword% OR d.content LIKE %:keyword%)")
    Page<KnowledgeDocument> searchApprovedByKeyword(@Param("gameId") Long gameId, @Param("keyword") String keyword, Pageable pageable);

    /** 获取所有已通过审核的文档（用于 RAG 索引） */
    @Query("SELECT d FROM KnowledgeDocument d WHERE d.reviewStatus = 1 AND d.status = 1 AND d.deleted = 0")
    List<KnowledgeDocument> findAllApprovedAndIndexed();
}
