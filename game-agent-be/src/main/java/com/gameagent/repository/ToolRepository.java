package com.gameagent.repository;

import com.gameagent.entity.AgentTool;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 工具仓库
 */
@Repository
public interface ToolRepository extends MongoRepository<AgentTool, String> {
    
    List<AgentTool> findByEnabled(Integer enabled);
    List<AgentTool> findByCategory(String category);
    Optional<AgentTool> findByName(String name);
}
