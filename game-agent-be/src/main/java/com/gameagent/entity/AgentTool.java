package com.gameagent.entity;
import jakarta.persistence.*;import lombok.*;import java.time.LocalDateTime;
@Entity @Table(name="agent_tools") @Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AgentTool {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true,length=50) private String name;
    @Column(length=200) private String description;
    @Builder.Default @Column(name="created_at") private LocalDateTime createdAt=LocalDateTime.now();
}
