package com.gameagent.service;

import com.gameagent.entity.Conversation;
import com.gameagent.entity.Message;
import com.gameagent.repository.ConversationRepository;
import com.gameagent.repository.MessageRepository;
import com.gameagent.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 对话服务单元测试 - 验证核心业务逻辑
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ConversationService 单元测试")
class ConversationServiceTest {

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private MemoryService memoryService;

    @Mock
    private AgentService agentService;

    @Mock
    private UserService userService;

    @InjectMocks
    private ConversationService conversationService;

    private Conversation mockConversation;
    private final Long testUserId = 1L;
    private final Long testGameId = 1L;

    @BeforeEach
    void setUp() {
        mockConversation = Conversation.builder()
                .id(100L)
                .userId(testUserId)
                .gameId(testGameId)
                .gameName("CS2")
                .title("测试对话")
                .messageCount(0)
                .status(1)
                .lastMessageAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("创建对话 - 应成功创建并返回DTO")
    void createConversation_ShouldReturnDTO() {
        // given
        CreateConversationRequest request = new CreateConversationRequest();
        request.setGameId(testGameId);
        request.setGameName("CS2");
        request.setTitle("新对话");

        when(conversationRepository.save(any(Conversation.class)))
                .thenReturn(mockConversation);

        // when
        ConversationDTO result = conversationService.createConversation(testUserId, request);

        // then
        assertNotNull(result);
        assertEquals(100L, result.getId());
        assertEquals(testUserId, result.getUserId());
        assertEquals("CS2", result.getGameName());
        verify(conversationRepository, times(1)).save(any(Conversation.class));
    }

    @Test
    @DisplayName("创建带初始消息的对话 - 应保存消息并更新计数")
    void createConversation_WithInitialMessage_ShouldSaveMessage() {
        // given
        CreateConversationRequest request = new CreateConversationRequest();
        request.setGameId(testGameId);
        request.setGameName("CS2");
        request.setTitle("测试");
        request.setInitialMessage("怎么练枪？");

        when(conversationRepository.save(any(Conversation.class)))
                .thenReturn(mockConversation);

        // when
        ConversationDTO result = conversationService.createConversation(testUserId, request);

        // then
        assertNotNull(result);
        verify(messageRepository, times(1)).save(any(Message.class));
        verify(conversationRepository, atLeastOnce()).save(any(Conversation.class));
    }

    @Test
    @DisplayName("对话列表 - 游戏筛选过滤")
    void listConversations_WithGameFilter_ShouldFilter() {
        // given
        Page<Conversation> mockPage = new PageImpl<>(
                List.of(mockConversation),
                Pageable.ofSize(10),
                1
        );
        when(conversationRepository.findByUserIdAndGameIdAndStatus(
                eq(testUserId), eq(testGameId), eq(1), any(Pageable.class)))
                .thenReturn(mockPage);

        // when
        Page<ConversationDTO> result = conversationService
                .listConversations(testUserId, testGameId, 0, 10);

        // then
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("CS2", result.getContent().get(0).getGameName());
    }

    @Test
    @DisplayName("对话列表 - 无游戏筛选返回全部")
    void listConversations_WithoutGameFilter_ShouldReturnAll() {
        // given
        Page<Conversation> mockPage = new PageImpl<>(
                List.of(mockConversation),
                Pageable.ofSize(10),
                1
        );
        when(conversationRepository.findActiveByUserId(eq(testUserId), any(Pageable.class)))
                .thenReturn(mockPage);

        // when
        Page<ConversationDTO> result = conversationService
                .listConversations(testUserId, null, 0, 10);

        // then
        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
    }

    @Test
    @DisplayName("发送消息 - 无权限访问他人对话应抛异常")
    void sendMessage_UnauthorizedUser_ShouldThrowException() {
        // given
        Conversation otherConv = Conversation.builder()
                .id(200L)
                .userId(999L)  // 其他用户
                .gameId(testGameId)
                .status(1)
                .build();

        when(conversationRepository.findById(200L))
                .thenReturn(Optional.of(otherConv));

        SendMessageRequest request = new SendMessageRequest();
        request.setConversationId(200L);
        request.setContent("测试消息");

        // when & then
        assertThrows(RuntimeException.class, () ->
                conversationService.sendMessage(testUserId, request));
    }

    @Test
    @DisplayName("清除对话历史 - 拥有者可以清除")
    void clearConversation_OwnerCanClear_ShouldSucceed() {
        // given
        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(mockConversation));

        // when
        conversationService.clearConversation(100L, testUserId);

        // then
        verify(messageRepository, times(1)).deleteByConversationId(100L);
        verify(conversationRepository, times(1)).save(any(Conversation.class));
    }

    @Test
    @DisplayName("清除对话历史 - 非拥有者应抛异常")
    void clearConversation_NonOwner_ShouldThrowException() {
        // given
        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(mockConversation));

        // when & then
        assertThrows(RuntimeException.class, () ->
                conversationService.clearConversation(100L, 999L));
    }

    @Test
    @DisplayName("删除对话 - 逻辑删除并清理资源")
    void deleteConversation_ShouldSoftDeleteAndClean() {
        // given
        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(mockConversation));

        // when
        conversationService.deleteConversation(100L, testUserId);

        // then
        verify(messageRepository, times(1)).deleteByConversationId(100L);
        verify(memoryService, times(1)).clearAllMemory(testUserId, 100L);
        verify(conversationRepository, times(1)).save(any(Conversation.class));
    }

    @Test
    @DisplayName("获取对话上下文 - 应返回消息和记忆")
    void getConversationContext_ShouldReturnMessagesAndMemories() {
        // given
        Message msg = Message.builder()
                .id(1L)
                .conversationId(100L)
                .userId(testUserId)
                .role(1)
                .content("你好")
                .status(1)
                .build();

        when(conversationRepository.findById(100L))
                .thenReturn(Optional.of(mockConversation));
        when(messageRepository.findTop50ByConversationIdOrderByCreatedAtAsc(100L))
                .thenReturn(List.of(msg));
        when(memoryService.getRecentHistory(testUserId, 100L))
                .thenReturn(Collections.emptyList());

        // when
        List<MessageResponse> context = conversationService.getConversationContext(100L);

        // then
        assertNotNull(context);
        assertFalse(context.isEmpty());
        assertEquals("你好", context.get(0).getContent());
    }
}
