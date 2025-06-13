package com.gameagent.service;

import com.gameagent.entity.Memory;
import com.gameagent.repository.MemoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 记忆管理服务单元测试
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MemoryService 单元测试")
class MemoryServiceTest {

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ListOperations<String, Object> listOperations;

    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @InjectMocks
    private MemoryService memoryService;

    private final Long testUserId = 1L;
    private final Long testConversationId = 100L;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForList()).thenReturn(listOperations);
    }

    @Test
    @DisplayName("添加记忆 - 应保存到MongoDB")
    void addToMemory_ShouldSaveToMongoDB() {
        // given
        String content = "用户问：CS2怎么练枪？";
        when(memoryRepository.save(any(Memory.class))).thenAnswer(inv -> inv.getArgument(0));

        // when
        memoryService.addToMemory(testUserId, testConversationId, content);

        // then
        verify(memoryRepository, times(1)).save(any(Memory.class));
        verify(listOperations, times(1)).rightPush(anyString(), eq(content));
    }

    @Test
    @DisplayName("获取记忆 - 工作记忆类型应从Redis获取")
    void getFromMemory_WorkingType_ShouldGetFromRedis() {
        // given
        Memory mockMemory = Memory.builder()
                .id("mem-1")
                .userId(testUserId)
                .content("测试工作记忆")
                .createdAt(LocalDateTime.now())
                .build();

        when(listOperations.range(anyString(), eq(0L), eq(4L)))
                .thenReturn(List.of(mockMemory));

        // when
        List<Memory> result = memoryService.getFromMemory(testUserId, testConversationId, "WORKING", 5);

        // then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("测试工作记忆", result.get(0).getContent());
    }

    @Test
    @DisplayName("获取记忆 - 短期记忆类型应从MongoDB获取")
    void getFromMemory_ShortTermType_ShouldGetFromMongoDB() {
        // given
        Memory memory = Memory.builder()
                .id("mem-2")
                .userId(testUserId)
                .content("短期记忆内容")
                .createdAt(LocalDateTime.now())
                .build();

        when(memoryRepository.findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
                eq(testUserId), eq(testConversationId), eq(1), any(PageRequest.class)))
                .thenReturn(List.of(memory));

        // when
        List<Memory> result = memoryService.getFromMemory(testUserId, testConversationId, "SHORT_TERM", 10);

        // then
        assertNotNull(result);
        assertEquals(1, result.size());
    }

    @Test
    @DisplayName("搜索记忆 - Redis命中时直接返回")
    void searchMemory_RedisHit_ShouldReturnFromRedis() {
        // given
        String query = "CS2";
        Set<String> mockKeys = Set.of("memory:short_term:1:100");
        when(redisTemplate.keys(anyString())).thenReturn(mockKeys);
        when(listOperations.range(anyString(), eq(0L), eq(-1L)))
                .thenReturn(List.of("CS2练枪攻略相关"));

        // when
        List<Memory> result = memoryService.searchMemory(testUserId, query);

        // then
        assertNotNull(result);
        assertFalse(result.isEmpty());
        verify(memoryRepository, never()).findByUserIdAndContentContaining(anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("搜索记忆 - Redis未命中时从MongoDB查询")
    void searchMemory_RedisMiss_ShouldFallbackToMongoDB() {
        // given
        String query = "王者荣耀";
        when(redisTemplate.keys(anyString())).thenReturn(Collections.emptySet());

        Memory memory = Memory.builder()
                .id("mem-3")
                .content("王者荣耀出装推荐")
                .build();
        Page<Memory> mockPage = new PageImpl<>(List.of(memory));
        when(memoryRepository.findByUserIdAndContentContaining(
                eq(testUserId), eq(query), any(PageRequest.class)))
                .thenReturn(mockPage);

        // when
        List<Memory> result = memoryService.searchMemory(testUserId, query);

        // then
        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertEquals("王者荣耀出装推荐", result.get(0).getContent());
    }

    @Test
    @DisplayName("遗忘记忆 - 标记status为0")
    void forgetMemory_ShouldMarkAsForgotten() {
        // given
        Memory memory = Memory.builder()
                .id("mem-4")
                .status(1)
                .build();
        when(memoryRepository.findById("mem-4")).thenReturn(Optional.of(memory));

        // when
        boolean result = memoryService.forgetMemory("mem-4");

        // then
        assertTrue(result);
        verify(memoryRepository, times(1)).save(argThat(m -> m.getStatus() == 0));
    }

    @Test
    @DisplayName("遗忘记忆 - 不存在的ID应返回false")
    void forgetMemory_NonExistent_ShouldReturnFalse() {
        // given
        when(memoryRepository.findById("not-exist")).thenReturn(Optional.empty());

        // when
        boolean result = memoryService.forgetMemory("not-exist");

        // then
        assertFalse(result);
    }

    @Test
    @DisplayName("压缩记忆 - 应生成长期记忆")
    void compressMemory_ShouldGenerateLongTermMemory() {
        // given
        Memory m1 = Memory.builder().id("1").content("第一个记忆").status(1).build();
        Memory m2 = Memory.builder().id("2").content("第二个记忆").status(1).build();

        when(memoryRepository.findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
                eq(testUserId), eq(testConversationId), eq(1), any(PageRequest.class)))
                .thenReturn(List.of(m1, m2));
        when(memoryRepository.save(any(Memory.class))).thenAnswer(inv -> inv.getArgument(0));

        // when
        String summary = memoryService.compressMemory(testUserId, testConversationId);

        // then
        assertNotNull(summary);
        verify(memoryRepository, atLeastOnce()).save(any(Memory.class));
    }

    @Test
    @DisplayName("压缩记忆 - 无记忆时应返回空串")
    void compressMemory_NoMemories_ShouldReturnEmpty() {
        // given
        when(memoryRepository.findByUserIdAndConversationIdAndStatusOrderByCreatedAtDesc(
                anyLong(), anyLong(), anyInt(), any(PageRequest.class)))
                .thenReturn(Collections.emptyList());

        // when
        String result = memoryService.compressMemory(testUserId, testConversationId);

        // then
        assertEquals("", result);
    }

    @Test
    @DisplayName("获取最近历史 - Redis优先")
    void getRecentHistory_ShouldPreferRedis() {
        // given
        Memory redisMemory = Memory.builder()
                .id("red-1")
                .content("Redis中的记忆")
                .build();
        when(listOperations.range(anyString(), eq(0L), eq(9L)))
                .thenReturn(List.of(redisMemory));

        // when
        List<Memory> result = memoryService.getRecentHistory(testUserId, testConversationId);

        // then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("Redis中的记忆", result.get(0).getContent());
    }

    @Test
    @DisplayName("清除所有记忆 - 应删除Redis键和MongoDB记录")
    void clearAllMemory_ShouldCleanBoth() {
        // given
        Set<String> mockKeys = new HashSet<>(Set.of("memory:short_term:1:100:1"));
        when(redisTemplate.keys(anyString())).thenReturn(mockKeys);
        doNothing().when(memoryRepository).deleteByConversationId(anyLong());

        // when
        memoryService.clearAllMemory(testUserId, testConversationId);

        // then
        verify(redisTemplate, atLeastOnce()).delete(anySet());
        verify(memoryRepository, times(1)).deleteByConversationId(testConversationId);
    }

    @Test
    @DisplayName("更新记忆 - 应更新内容和摘要")
    void updateMemory_ShouldUpdateContentAndSummary() {
        // given
        Memory existing = Memory.builder()
                .id("mem-update")
                .content("旧内容")
                .accessCount(5)
                .build();
        when(memoryRepository.findById("mem-update")).thenReturn(Optional.of(existing));

        // when
        boolean result = memoryService.updateMemory("mem-update", "新内容更新");

        // then
        assertTrue(result);
        verify(memoryRepository, times(1)).save(argThat(m ->
                "新内容更新".equals(m.getContent()) && m.getAccessCount() == 6));
    }
}
