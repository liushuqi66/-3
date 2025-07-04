package com.gameagent.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
@Entity @Table(name="conversations") @Data @Builder @NoArgsConstructor @AllArgsConstructor
public class Conversation {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=100) private String title;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id",nullable=false) private User user;
    @Column(name="game_id") private String gameId;
    @Column(length=2000) private String description;
    @Builder.Default @Column(name="is_active") private Boolean isActive=true;
    @Builder.Default @Column(name="created_at",updatable=false) private LocalDateTime createdAt=LocalDateTime.now();
    @Column(name="updated_at") private LocalDateTime updatedAt;
    @PreUpdate protected void onUpdate() { updatedAt=LocalDateTime.now(); }
}
