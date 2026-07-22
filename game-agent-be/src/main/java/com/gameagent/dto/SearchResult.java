package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 搜索结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResult {
    
    private Long documentId;
    private String title;
    private String content;
    private String category;
    private Float score;
    private Float rerankScore;
    private Map<String, Object> metadata;
    private String source;
    private String url;
}
