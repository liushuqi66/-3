package com.gameagent.repository;

import com.gameagent.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 刷新令牌Repository
 */
@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    
    Optional<RefreshToken> findByToken(String token);
    
    List<RefreshToken> findByUserId(Long userId);
    
    List<RefreshToken> findByUserIdAndStatus(Long userId, Integer status);
    
    @Modifying
    @Query("UPDATE RefreshToken r SET r.status = :status WHERE r.userId = :userId")
    int updateStatusByUserId(@Param("userId") Long userId, @Param("status") Integer status);
    
    @Modifying
    @Query("UPDATE RefreshToken r SET r.status = 0 WHERE r.token = :token")
    int revokeByToken(@Param("token") String token);

    @Modifying
    @Query("DELETE FROM RefreshToken r WHERE r.token = :token")
    int deleteByToken(@Param("token") String token);
}
