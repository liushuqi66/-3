package com.gameagent.repository;

import com.gameagent.entity.GameData;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 游戏数据Repository
 */
@Repository
public interface GameDataRepository extends MongoRepository<GameData, String> {
    
    Optional<GameData> findByGameIdAndDataTypeAndName(Long gameId, String dataType, String name);
    
    List<GameData> findByGameIdAndDataType(Long gameId, String dataType);

    List<GameData> findByDataType(String dataType);

    List<GameData> findByGameIdAndDataTypeAndNameContaining(Long gameId, String dataType, String keyword, Pageable pageable);

    List<GameData> findByDataTypeAndNameContainingIgnoreCase(String dataType, String name);

    List<GameData> findByDataTypeAndGameId(String dataType, Long gameId);

    Page<GameData> findByGameIdAndDataType(Long gameId, String dataType, Pageable pageable);

    @Query("{ 'gameId': ?0, 'dataType': ?1, 'attributes.overall': { $exists: true } }")
    List<GameData> findBestByRole(Long gameId, String role, int limit);
    
    long countByGameIdAndDataType(Long gameId, String dataType);
    
    void deleteByGameId(Long gameId);
}
