-- ========================================
-- 钉钉告警系统数据库初始化脚本
-- 版本: 1.5.8
-- 创建时间: 2024-01-01
-- 更新时间: 2024-12-19
-- 描述: 钉钉告警系统的完整数据库结构和初始化数据
-- 特性: 移除唯一索引限制、新增AI配置表、支持重复名称数据
-- ========================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS `dingtalk_alert` 
    DEFAULT CHARACTER SET utf8mb4 
    COLLATE utf8mb4_unicode_ci;

USE `dingtalk_alert`;

-- ========================================
-- 基础配置表
-- ========================================

-- 数据库配置表
CREATE TABLE IF NOT EXISTS `database_config` (
    `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `config_name` VARCHAR(100) NOT NULL COMMENT '配置名称',
    `url` VARCHAR(500) NOT NULL COMMENT '数据库连接URL',
    `username` VARCHAR(100) NOT NULL COMMENT '用户名',
    `password` VARCHAR(200) NOT NULL COMMENT '密码',
    `driver_class_name` VARCHAR(200) NOT NULL DEFAULT 'com.mysql.cj.jdbc.Driver' COMMENT '驱动类名',
    `test_sql` VARCHAR(200) DEFAULT 'SELECT 1' COMMENT '测试SQL',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    `remark` TEXT COMMENT '备注',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`),
    KEY `idx_config_name` (`config_name`),
    KEY `idx_enabled` (`enabled`),
    KEY `idx_deleted` (`deleted`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据库配置表';

-- 钉钉配置表
CREATE TABLE IF NOT EXISTS `dingtalk_config` (
    `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name` VARCHAR(100) NOT NULL COMMENT '配置名称',
    `webhook_url` VARCHAR(500) NOT NULL COMMENT 'Webhook地址',
    `secret` VARCHAR(200) COMMENT '密钥',
    `description` TEXT COMMENT '描述',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    `create_by` VARCHAR(50) DEFAULT 'system' COMMENT '创建人',
    `update_by` VARCHAR(50) DEFAULT 'system' COMMENT '更新人',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`),
    KEY `idx_name` (`name`),
    KEY `idx_enabled` (`enabled`),
    KEY `idx_deleted` (`deleted`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='钉钉配置表';

-- 告警模板表
CREATE TABLE IF NOT EXISTS `alert_template` (
    `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `template_name` VARCHAR(100) NOT NULL COMMENT '模板名称',
    `template_content` TEXT NOT NULL COMMENT '模板内容',
    `template_fields` TEXT COMMENT '模板字段（JSON格式）',
    `template_type` VARCHAR(20) NOT NULL DEFAULT 'text' COMMENT '模板类型：text、markdown',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    `is_custom` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否为自定义模板',
    `task_id` BIGINT(20) COMMENT '关联的任务ID（仅自定义模板）',
    `remark` TEXT COMMENT '备注',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`),
    KEY `idx_template_name` (`template_name`),
    KEY `idx_enabled` (`enabled`),
    KEY `idx_deleted` (`deleted`),
    KEY `idx_is_custom` (`is_custom`),
    KEY `idx_task_id` (`task_id`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='告警模板表';

-- AI配置表
CREATE TABLE IF NOT EXISTS `ai_config` (
    `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `config_name` VARCHAR(100) NOT NULL COMMENT '配置名称',
    `model_name` VARCHAR(100) NOT NULL COMMENT '模型名称',
    `api_key` VARCHAR(500) NOT NULL COMMENT 'API密钥',
    `api_url` VARCHAR(500) NOT NULL COMMENT 'API地址',
    `timeout` INT(11) DEFAULT 30 COMMENT '超时时间(秒)',
    `max_retries` INT(11) DEFAULT 3 COMMENT '最大重试次数',
    `temperature` DECIMAL(3,2) DEFAULT 0.70 COMMENT '温度参数',
    `max_tokens` INT(11) DEFAULT 2000 COMMENT '最大Token数',
    `system_prompt` TEXT COMMENT '系统提示词',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    `remark` VARCHAR(500) COMMENT '备注',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`),
    KEY `idx_config_name` (`config_name`),
    KEY `idx_model_name` (`model_name`),
    KEY `idx_enabled` (`enabled`),
    KEY `idx_deleted` (`deleted`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI配置表';

-- ========================================
-- 核心业务表
-- ========================================

-- 查询任务表
CREATE TABLE IF NOT EXISTS `query_task` (
    `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `task_name` VARCHAR(100) NOT NULL COMMENT '任务名称',
    `sql_content` TEXT NOT NULL COMMENT 'SQL语句',
    `database_config_id` BIGINT(20) NOT NULL COMMENT '数据库配置ID',
    `alert_template_id` BIGINT(20) COMMENT '告警模板ID',
    `cron_expression` VARCHAR(100) NOT NULL COMMENT 'Cron表达式',
    `enabled` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    `status` VARCHAR(20) DEFAULT 'STOPPED' COMMENT '任务状态：RUNNING、STOPPED、PAUSED',
    `last_execute_time` DATETIME COMMENT '最后执行时间',
    `next_execute_time` DATETIME COMMENT '下次执行时间',
    `execute_count` INT(11) NOT NULL DEFAULT 0 COMMENT '执行次数',
    `success_count` INT(11) NOT NULL DEFAULT 0 COMMENT '成功次数',
    `failure_count` INT(11) NOT NULL DEFAULT 0 COMMENT '失败次数',
    `remark` TEXT COMMENT '备注',
    -- 告警配置字段
    `alert_condition` VARCHAR(100) COMMENT '告警条件',
    `threshold` INT(11) COMMENT '告警阈值',
    `result_mode` VARCHAR(20) DEFAULT 'single_row' COMMENT 'SQL结果模式：single_row、multi_row',
    `target_field` VARCHAR(100) COMMENT '多行模式目标字段名',
    `result_format` VARCHAR(20) DEFAULT 'table' COMMENT '多行模式结果格式：table、list、json',
    `threshold_mode` VARCHAR(20) DEFAULT 'count' COMMENT '阈值模式：count、value',
    `threshold_field` VARCHAR(100) COMMENT '阈值字段名',
    -- 钉钉配置字段
    `dingtalk_config_id` BIGINT(20) COMMENT '钉钉配置ID',
    `at_all` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否@所有人',
    `at_mobiles` TEXT COMMENT '@指定人员手机号',
    `custom_dingtalk_data` JSON COMMENT '自定义钉钉配置数据',
    `dingtalk_mode` VARCHAR(20) DEFAULT 'existing' COMMENT '钉钉配置模式：existing-现有配置，custom-自定义配置',
    -- 模板配置字段
    `template_mode` VARCHAR(20) DEFAULT 'existing' COMMENT '模板模式：existing-现有模板，custom-自定义模板',
    `custom_template_data` JSON COMMENT '自定义模板配置数据',
    -- 系统字段
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`),
    KEY `idx_task_name` (`task_name`),
    -- 外键索引
    KEY `idx_database_config_id` (`database_config_id`),
    KEY `idx_alert_template_id` (`alert_template_id`),
    KEY `idx_dingtalk_config_id` (`dingtalk_config_id`),
    -- 状态索引
    KEY `idx_enabled` (`enabled`),
    KEY `idx_status` (`status`),
    KEY `idx_deleted` (`deleted`),
    -- 执行时间索引
    KEY `idx_next_execute_time` (`next_execute_time`, `enabled`),
    KEY `idx_last_execute_time` (`last_execute_time`),
    -- 复合索引
    KEY `idx_enabled_status` (`enabled`, `status`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='查询任务表';

-- ========================================
-- 执行记录表
-- ========================================

-- 执行记录表
CREATE TABLE IF NOT EXISTS `execute_record` (
    `id` BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `execution_id` VARCHAR(50) NOT NULL COMMENT '执行ID（雪花算法生成的唯一ID）',
    `task_id` BIGINT(20) NOT NULL COMMENT '任务ID',
    `task_name` VARCHAR(100) NOT NULL COMMENT '任务名称',
    `status` VARCHAR(20) NOT NULL COMMENT '执行状态：SUCCESS、FAILURE、RUNNING',
    `result_count` INT(11) DEFAULT 0 COMMENT '查询结果数量',
    `result_content` LONGTEXT COMMENT '查询结果内容（JSON格式）',
    `dingtalk_status` VARCHAR(20) COMMENT '钉钉推送状态：SUCCESS、FAILURE、SKIP',
    `dingtalk_response` TEXT COMMENT '钉钉推送响应',
    `execute_duration` BIGINT(20) COMMENT '执行耗时（毫秒）',
    `error_message` TEXT COMMENT '错误信息',
    `sql_query` LONGTEXT COMMENT 'SQL查询语句',
    `logs` LONGTEXT COMMENT '执行日志',
    `start_time` DATETIME NOT NULL COMMENT '开始时间',
    `end_time` DATETIME COMMENT '结束时间',
    `is_alert` TINYINT(1) DEFAULT 0 COMMENT '是否告警',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_execution_id` (`execution_id`),
    -- 基础索引
    KEY `idx_task_id` (`task_id`),
    KEY `idx_status` (`status`),
    KEY `idx_start_time` (`start_time`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_is_alert` (`is_alert`),
    KEY `idx_deleted` (`deleted`),
    -- 复合索引
    KEY `idx_task_status` (`task_id`, `status`),
    KEY `idx_time_range` (`start_time`, `end_time`),
    KEY `idx_task_time` (`task_id`, `start_time`),
    KEY `idx_status_time` (`status`, `start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='执行记录表';

-- ========================================
-- 外键约束
-- ========================================

-- 添加外键约束（可选，根据需要启用）
-- ALTER TABLE `query_task` ADD CONSTRAINT `fk_query_task_database_config` 
--     FOREIGN KEY (`database_config_id`) REFERENCES `database_config` (`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
-- ALTER TABLE `query_task` ADD CONSTRAINT `fk_query_task_alert_template` 
--     FOREIGN KEY (`alert_template_id`) REFERENCES `alert_template` (`id`) ON DELETE SET NULL ON UPDATE CASCADE;
-- ALTER TABLE `query_task` ADD CONSTRAINT `fk_query_task_dingtalk_config` 
--     FOREIGN KEY (`dingtalk_config_id`) REFERENCES `dingtalk_config` (`id`) ON DELETE SET NULL ON UPDATE CASCADE;
-- ALTER TABLE `execute_record` ADD CONSTRAINT `fk_execute_record_task` 
--     FOREIGN KEY (`task_id`) REFERENCES `query_task` (`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- ========================================
-- 初始化数据
-- ========================================

-- 数据库配置示例数据
INSERT INTO `database_config` (
    `config_name`, `url`, `username`, `password`, 
    `driver_class_name`, `test_sql`, `enabled`, `remark`
) VALUES 
(
    '本地MySQL测试库', 
    'jdbc:mysql://localhost:3306/test?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true', 
    'root', 
    'password', 
    'com.mysql.cj.jdbc.Driver', 
    'SELECT 1 as test_connection', 
    1, 
    '本地开发测试数据库，用于开发和测试环境'
),
(
    '生产MySQL数据库', 
    'jdbc:mysql://prod-db:3306/production?useUnicode=true&characterEncoding=utf8&useSSL=true&serverTimezone=Asia/Shanghai', 
    'prod_user', 
    'prod_password', 
    'com.mysql.cj.jdbc.Driver', 
    'SELECT 1 as test_connection', 
    0, 
    '生产环境数据库，请谨慎操作'
);

-- 钉钉配置示例数据
INSERT INTO `dingtalk_config` (
    `name`, `webhook_url`, `secret`, `description`, `enabled`
) VALUES 
(
    '默认告警机器人', 
    'https://oapi.dingtalk.com/robot/send?access_token=YOUR_ACCESS_TOKEN_HERE', 
    'YOUR_SECRET_KEY_HERE', 
    '系统默认告警机器人，用于发送一般性告警信息', 
    1
),
(
    '紧急告警机器人', 
    'https://oapi.dingtalk.com/robot/send?access_token=EMERGENCY_ACCESS_TOKEN_HERE', 
    'EMERGENCY_SECRET_KEY_HERE', 
    '紧急告警专用机器人，用于发送重要告警信息', 
    1
),
(
    '测试机器人', 
    'https://oapi.dingtalk.com/robot/send?access_token=TEST_ACCESS_TOKEN_HERE', 
    'TEST_SECRET_KEY_HERE', 
    '测试环境专用机器人，用于开发测试', 
    0
);

-- 告警模板示例数据
INSERT INTO `alert_template` (
    `template_name`, `template_content`, `template_fields`, 
    `template_type`, `enabled`, `remark`
) VALUES 
(
    '数据库监控告警模板', 
    '🔔 数据库监控告警\n\n📊 **监控信息**\n- 数据库：${database}\n- 表名：${table_name}\n- 当前记录数：${count}\n- 告警阈值：${threshold}\n- 状态：${status}\n\n⏰ 告警时间：${alert_time}', 
    '["database", "table_name", "count", "threshold", "status", "alert_time"]', 
    'text', 
    1, 
    '数据库表记录数监控告警模板'
),
(
    '系统异常告警模板', 
    '## 🚨 系统异常告警\n\n### 📋 异常详情\n\n**系统名称：** ${system_name}\n\n**异常类型：** ${error_type}\n\n**异常信息：** \n```\n${error_message}\n```\n\n**发生时间：** ${occur_time}\n\n**处理建议：** ${suggestion}\n\n---\n> 请及时处理该异常，避免影响系统正常运行', 
    '["system_name", "error_type", "error_message", "occur_time", "suggestion"]', 
    'markdown', 
    1, 
    '系统异常告警Markdown模板'
),
(
    '性能监控告警模板', 
    '⚡ **性能监控告警**\n\n🖥️ **服务器：** ${server_name}\n📈 **指标类型：** ${metric_type}\n📊 **当前值：** ${current_value}\n⚠️ **阈值：** ${threshold_value}\n📅 **监控时间：** ${monitor_time}\n\n💡 **建议：** ${recommendation}', 
    '["server_name", "metric_type", "current_value", "threshold_value", "monitor_time", "recommendation"]', 
    'text', 
    1, 
    '服务器性能监控告警模板'
);

-- AI配置示例数据
INSERT INTO `ai_config` (
    `config_name`, `model_name`, `api_key`, `api_url`, 
    `timeout`, `max_retries`, `temperature`, `max_tokens`, 
    `system_prompt`, `enabled`, `remark`
) VALUES 
(
    'OpenAI GPT-4配置', 
    'gpt-4', 
    'YOUR_OPENAI_API_KEY_HERE', 
    'https://api.openai.com/v1/chat/completions', 
    30, 
    3, 
    0.70, 
    2000, 
    '你是一个专业的数据库性能分析专家。请分析以下SQL查询的性能，并提供具体的警告和优化建议。\n\n**分析要点：**\n- 检查索引使用情况\n- 分析查询执行计划\n- 评估查询复杂度\n- 识别潜在的性能瓶颈\n\n**输出要求：**\n- 警告：列出发现的性能问题\n- 建议：提供具体的优化建议\n\n请确保建议具体可行，避免泛泛而谈。', 
    1, 
    'OpenAI GPT-4模型配置，用于SQL性能分析'
),
(
    'OpenAI GPT-3.5配置', 
    'gpt-3.5-turbo', 
    'YOUR_OPENAI_API_KEY_HERE', 
    'https://api.openai.com/v1/chat/completions', 
    20, 
    2, 
    0.50, 
    1500, 
    '你是一个数据库性能分析助手。请分析SQL查询性能并提供优化建议。', 
    0, 
    'OpenAI GPT-3.5模型配置，备用AI分析服务'
),
(
    '本地AI模型配置', 
    'local-llm', 
    'local_api_key', 
    'http://localhost:8080/v1/chat/completions', 
    60, 
    1, 
    0.30, 
    1000, 
    '请分析SQL性能并提供优化建议。', 
    0, 
    '本地部署的AI模型配置，用于内网环境'
);

-- 查询任务示例数据
INSERT INTO `query_task` (
    `task_name`, `sql_content`, `database_config_id`, `alert_template_id`, 
    `dingtalk_config_id`, `cron_expression`, `enabled`, `status`, 
    `result_mode`, `threshold_mode`, `threshold`, `remark`
) VALUES 
(
    '用户表记录数监控', 
    'SELECT \n    "dingtalk_alert" as database,\n    "users" as table_name,\n    COUNT(*) as count,\n    10000 as threshold,\n    CASE WHEN COUNT(*) > 10000 THEN "⚠️ 异常" ELSE "✅ 正常" END as status,\n    NOW() as alert_time\nFROM information_schema.tables \nWHERE table_schema = "dingtalk_alert" AND table_name = "query_task"', 
    1, 
    1, 
    1, 
    '0 */10 * * * ?', 
    0, 
    'STOPPED', 
    'single_row', 
    'count', 
    10000, 
    '每10分钟检查用户表记录数，超过10000条时告警'
),
(
    '系统错误日志监控', 
    'SELECT \n    "dingtalk_alert" as system_name,\n    "DATABASE_ERROR" as error_type,\n    "检测到数据库连接异常" as error_message,\n    NOW() as occur_time,\n    "请检查数据库连接状态和配置" as suggestion\nFROM dual\nWHERE 1=0', 
    1, 
    2, 
    2, 
    '0 */5 * * * ?', 
    0, 
    'STOPPED', 
    'single_row', 
    'count', 
    1, 
    '每5分钟检查系统错误日志，发现错误时立即告警'
),
(
    '任务执行状态监控', 
    'SELECT \n    "dingtalk_alert" as server_name,\n    "TASK_FAILURE_RATE" as metric_type,\n    CONCAT(ROUND(AVG(CASE WHEN status = "FAILURE" THEN 1 ELSE 0 END) * 100, 2), "%") as current_value,\n    "5%" as threshold_value,\n    NOW() as monitor_time,\n    "检查任务配置和数据库连接" as recommendation\nFROM execute_record \nWHERE create_time > DATE_SUB(NOW(), INTERVAL 1 HOUR)\nHAVING AVG(CASE WHEN status = "FAILURE" THEN 1 ELSE 0 END) > 0.05', 
    1, 
    3, 
    1, 
    '0 0 */1 * * ?', 
    0, 
    'STOPPED', 
    'single_row', 
    'count', 
    1, 
    '每小时检查任务失败率，超过5%时告警'
);

-- ========================================
-- 提交事务
-- ========================================

COMMIT;

-- ========================================
-- 脚本执行完成提示
-- ========================================

-- 显示初始化完成信息
SELECT 
    '数据库初始化完成' as message,
    (
        SELECT COUNT(*) FROM database_config WHERE deleted = 0
    ) as database_configs,
    (
        SELECT COUNT(*) FROM dingtalk_config WHERE deleted = 0
    ) as dingtalk_configs,
    (
        SELECT COUNT(*) FROM alert_template WHERE deleted = 0
    ) as alert_templates,
    (
        SELECT COUNT(*) FROM ai_config WHERE deleted = 0
    ) as ai_configs,
    (
        SELECT COUNT(*) FROM query_task WHERE deleted = 0
    ) as query_tasks;

-- 显示版本信息
SELECT 
    '钉钉告警系统' as system_name,
    '1.5.8' as version,
    NOW() as init_time,
    '已移除唯一索引限制，新增AI配置表' as note;