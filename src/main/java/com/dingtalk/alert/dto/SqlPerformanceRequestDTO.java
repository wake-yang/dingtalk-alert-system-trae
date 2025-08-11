package com.dingtalk.alert.dto;

/**
 * SQL性能分析请求DTO
 * @author system
 * @date 2024-01-01
 */
public class SqlPerformanceRequestDTO {
    
    /**
     * SQL查询语句
     */
    private String sqlQuery;
    
    /**
     * 数据库配置ID
     */
    private Long databaseConfigId;
    
    public SqlPerformanceRequestDTO() {}
    
    public SqlPerformanceRequestDTO(String sqlQuery, Long databaseConfigId) {
        this.sqlQuery = sqlQuery;
        this.databaseConfigId = databaseConfigId;
    }
    
    public String getSqlQuery() {
        return sqlQuery;
    }
    
    public void setSqlQuery(String sqlQuery) {
        this.sqlQuery = sqlQuery;
    }
    
    public Long getDatabaseConfigId() {
        return databaseConfigId;
    }
    
    public void setDatabaseConfigId(Long databaseConfigId) {
        this.databaseConfigId = databaseConfigId;
    }
    
    @Override
    public String toString() {
        return "SqlPerformanceRequestDTO{" +
                "sqlQuery='" + sqlQuery + '\'' +
                ", databaseConfigId=" + databaseConfigId +
                '}';
    }
}