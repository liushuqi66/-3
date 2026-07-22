package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 搜索请求
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchRequest {
    
    private String query;
    private Long gameId;
    private Integer topK;
    private String category;
    private String searchType;  // semantic, keyword, hybrid
    
    public Integer getTopK() {
        return topK != null ? topK : 5;
    }
    
    public String getSearchType() {
        return searchType != null ? searchType : "hybrid";
    }
}
