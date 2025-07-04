package com.gameagent.repository;
import com.gameagent.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
@Repository
public interface ConversationRepository extends JpaRepository<Conversation, Long> {}
