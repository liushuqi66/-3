package com.gameagent.service;
import com.gameagent.dto.ConversationDTO; import com.gameagent.entity.Conversation; import com.gameagent.entity.User;
import com.gameagent.repository.ConversationRepository; import com.gameagent.repository.UserRepository;
import lombok.RequiredArgsConstructor; import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Slf4j @Service @RequiredArgsConstructor
public class ConversationService {
    private final ConversationRepository conversationRepository; private final UserRepository userRepository;
    @Transactional
    public Conversation create(Long uid,ConversationDTO d){
        User u=userRepository.findById(uid).orElseThrow(()->new IllegalArgumentException("用户不存在"));
        return conversationRepository.save(Conversation.builder().title(d.getTitle()!=null?d.getTitle():"新对话").user(u).gameId(d.getGameId()).build());
    }
    public List<Conversation> listByUser(Long uid){return conversationRepository.findByUserIdAndIsActiveTrueOrderByUpdatedAtDesc(uid);}
    public Conversation get(Long id){return conversationRepository.findById(id).orElseThrow(()->new IllegalArgumentException("对话不存在"));}
}
