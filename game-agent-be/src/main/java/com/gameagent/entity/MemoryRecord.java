package com.gameagent.entity;
import lombok.*;import org.springframework.data.annotation.Id;import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;
@Document("memory_records") @Data @Builder @NoArgsConstructor @AllArgsConstructor
public class MemoryRecord {
    @Id private String id;private Long userId;private Long conversationId;
    private String type;private String content;private double importance;
    @Builder.Default private LocalDateTime createdAt=LocalDateTime.now();
}
