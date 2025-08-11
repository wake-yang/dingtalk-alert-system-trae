package com.dingtalk.alert.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI配置实体类
 * @author system
 * @date 2024-01-01
 */
@Data
@TableName("ai_config")
public class AiConfig {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 配置名称
     */
    private String configName;
    
    /**
     * AI模型名称
     */
    private String modelName;
    
    /**
     * API密钥
     */
    private String apiKey;
    
    /**
     * API地址
     */
    private String apiUrl;
    
    /**
     * 请求超时时间（秒）
     */
    private Integer timeout;
    
    /**
     * 最大重试次数
     */
    private Integer maxRetries;
    
    /**
     * 是否启用
     */
    private Boolean enabled;
    
    /**
     * 系统提示词
     */
    private String systemPrompt;
    
    /**
     * 温度参数（0.0-1.0）
     */
    private Double temperature;
    
    /**
     * 最大输出token数
     */
    private Integer maxTokens;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
    
    /**
     * 备注
     */
    private String remark;
}