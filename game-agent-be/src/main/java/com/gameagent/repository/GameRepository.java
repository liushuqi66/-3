package com.gameagent.repository;

import com.gameagent.entity.Game;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GameRepository extends JpaRepository<Game, Long> {

    List<Game> findByStatusAndDeleted(Integer status, Integer deleted);

    Optional<Game> findByName(String name);

    List<Game> findByStatusAndDeletedOrderBySortOrderAsc(Integer status, Integer deleted);

    long countByStatusAndDeleted(Integer status, Integer deleted);
}
