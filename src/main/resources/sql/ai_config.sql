-- AI配置表
CREATE TABLE IF NOT EXISTS ai_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    config_name VARCHAR(100) NOT NULL COMMENT '配置名称',
    model_name VARCHAR(100) NOT NULL COMMENT '模型名称',
    api_key VARCHAR(500) NOT NULL COMMENT 'API密钥',
    api_url VARCHAR(500) NOT NULL COMMENT 'API地址',
    timeout INT DEFAULT 30 COMMENT '超时时间(秒)',
    max_retries INT DEFAULT 3 COMMENT '最大重试次数',
    temperature DECIMAL(3,2) DEFAULT 0.70 COMMENT '温度参数',
    max_tokens INT DEFAULT 2000 COMMENT '最大Token数',
    system_prompt TEXT COMMENT '系统提示词',
    enabled BOOLEAN DEFAULT TRUE COMMENT '是否启用',
    remark VARCHAR(500) COMMENT '备注',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_config_name (config_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI配置表';

-- 插入默认配置示例
INSERT INTO ai_config (config_name, model_name, api_key, api_url, system_prompt, remark) VALUES 
('OpenAI GPT-3.5', 'gpt-3.5-turbo', 'your-api-key-here', 'https://api.openai.com/v1/chat/completions', 
'你是一个专业的SQL性能分析专家。请根据提供的EXPLAIN执行计划结果，分析SQL查询的性能问题，并提供具体的优化建议。

请按照以下格式返回分析结果：

**性能问题：**
- 列出发现的性能问题

**优化建议：**
- 提供具体的优化建议

请确保建议具体可行，避免泛泛而谈。', 
'默认OpenAI配置，需要替换真实的API密钥');