package com.gameagent.repository;

import com.gameagent.entity.UserPreference;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 用户偏好Repository
 */
@Repository
public interface UserPreferenceRepository extends MongoRepository<UserPreference, String> {
    
    Optional<UserPreference> findByUserId(Long userId);
    
    boolean existsByUserId(Long userId);
}
