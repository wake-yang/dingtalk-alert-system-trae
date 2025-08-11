package com.dingtalk.alert.dto;

import lombok.Data;

import java.util.List;

/**
 * 导出任务请求DTO
 * 
 * @author Claude 4 Sonnet
 * @since 2024-01-01
 */
@Data
public class ExportTaskRequestDTO {
    
    /**
     * 导出格式：json 或 excel
     */
    private String format = "json";
    
    /**
     * 要导出的任务ID列表，如果为空则导出全部
     */
    private List<Long> taskIds;
}