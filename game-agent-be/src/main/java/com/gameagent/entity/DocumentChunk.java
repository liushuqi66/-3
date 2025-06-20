package com.gameagent.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 文档分块实体类
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "document_chunks")
public class DocumentChunk {
    
    @Id
    private String id;
    
    @Indexed
    private Long documentId;
    
    @Indexed
    private Long gameId;
    
    private String content;
    
    private Integer chunkIndex;  // 在文档中的位置
    
    private String category;
    
    private List<String> keywords;
    
    // 向量嵌入
    private float[] embedding;
    
    private Map<String, Object> metadata;
    
    private LocalDateTime createdAt;
}
