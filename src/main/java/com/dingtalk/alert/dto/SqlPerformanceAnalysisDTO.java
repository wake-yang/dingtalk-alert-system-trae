package com.dingtalk.alert.dto;

import java.util.List;
import java.util.Map;

/**
 * SQL性能分析结果DTO
 * @author system
 * @date 2024-01-01
 */
public class SqlPerformanceAnalysisDTO {
    
    /**
     * 执行时间（毫秒）
     */
    private Long executionTime;
    
    /**
     * 返回行数
     */
    private Integer returnRows;
    
    /**
     * 性能等级：优秀、良好、一般、较差
     */
    private String performanceLevel;
    
    /**
     * 警告信息列表
     */
    private List<String> warnings;
    
    /**
     * 优化建议列表
     */
    private List<String> suggestions;
    
    /**
     * EXPLAIN分析结果
     */
    private List<Map<String, Object>> explainResult;
    
    /**
     * AI模型名称
     */
    private String modelName;
    
    public SqlPerformanceAnalysisDTO() {}
    
    public SqlPerformanceAnalysisDTO(Long executionTime, Integer returnRows, String performanceLevel,
                                   List<String> warnings, List<String> suggestions, 
                                   List<Map<String, Object>> explainResult, String modelName) {
        this.executionTime = executionTime;
        this.returnRows = returnRows;
        this.performanceLevel = performanceLevel;
        this.warnings = warnings;
        this.suggestions = suggestions;
        this.explainResult = explainResult;
        this.modelName = modelName;
    }
    
    public Long getExecutionTime() {
        return executionTime;
    }
    
    public void setExecutionTime(Long executionTime) {
        this.executionTime = executionTime;
    }
    
    public Integer getReturnRows() {
        return returnRows;
    }
    
    public void setReturnRows(Integer returnRows) {
        this.returnRows = returnRows;
    }
    
    public String getPerformanceLevel() {
        return performanceLevel;
    }
    
    public void setPerformanceLevel(String performanceLevel) {
        this.performanceLevel = performanceLevel;
    }
    
    public List<String> getWarnings() {
        return warnings;
    }
    
    public void setWarnings(List<String> warnings) {
        this.warnings = warnings;
    }
    
    public List<String> getSuggestions() {
        return suggestions;
    }
    
    public void setSuggestions(List<String> suggestions) {
        this.suggestions = suggestions;
    }
    
    public List<Map<String, Object>> getExplainResult() {
        return explainResult;
    }
    
    public void setExplainResult(List<Map<String, Object>> explainResult) {
        this.explainResult = explainResult;
    }
    
    public String getModelName() {
        return modelName;
    }
    
    public void setModelName(String modelName) {
        this.modelName = modelName;
    }
    
    @Override
    public String toString() {
        return "SqlPerformanceAnalysisDTO{" +
                "executionTime=" + executionTime +
                ", returnRows=" + returnRows +
                ", performanceLevel='" + performanceLevel + '\'' +
                ", warnings=" + warnings +
                ", suggestions=" + suggestions +
                ", explainResult=" + explainResult +
                ", modelName='" + modelName + '\'' +
                '}';
    }
}