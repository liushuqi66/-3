package com.gameagent.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
@Entity @Table(name="users") @Data @Builder @NoArgsConstructor @AllArgsConstructor
public class User {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(unique=true,nullable=false,length=50) private String username;
    @Column(unique=true,nullable=false,length=100) private String email;
    @Column(nullable=false) private String password;
    @Column(length=50) private String nickname;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private UserRole role;
    @Builder.Default private Boolean enabled = true;
    @Builder.Default @Column(name="created_at",updatable=false) private LocalDateTime createdAt=LocalDateTime.now();
    @Column(name="updated_at") private LocalDateTime updatedAt;
    @Column(name="last_login_at") private LocalDateTime lastLoginAt;
    @PreUpdate protected void onUpdate() { updatedAt=LocalDateTime.now(); }
    public enum UserRole { USER, ADMIN }
}
