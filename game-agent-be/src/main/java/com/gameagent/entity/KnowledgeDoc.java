package com.gameagent.entity;
import lombok.*;import org.springframework.data.annotation.Id;import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;import java.util.List;
@Document("knowledge_docs") @Data @Builder @NoArgsConstructor @AllArgsConstructor
public class KnowledgeDoc {
    @Id private String id;private String title;private String gameId;private String content;private List<Double> embedding;
    @Builder.Default private LocalDateTime createdAt=LocalDateTime.now();
}
