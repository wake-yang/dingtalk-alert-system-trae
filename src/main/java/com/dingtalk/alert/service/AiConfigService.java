package com.dingtalk.alert.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.dingtalk.alert.entity.AiConfig;
import com.dingtalk.alert.mapper.AiConfigMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * AI配置服务类
 * @author system
 * @date 2024-01-01
 */
@Slf4j
@Service
public class AiConfigService extends ServiceImpl<AiConfigMapper, AiConfig> {
    
    /**
     * 获取启用的AI配置
     */
    public AiConfig getEnabledConfig() {
        QueryWrapper<AiConfig> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("enabled", true)
                   .orderByDesc("update_time")
                   .last("LIMIT 1");
        return this.getOne(queryWrapper);
    }
    
    /**
     * 获取所有启用的AI配置
     */
    public List<AiConfig> getEnabledConfigs() {
        QueryWrapper<AiConfig> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("enabled", true)
                   .orderByDesc("update_time");
        return this.list(queryWrapper);
    }
    
    /**
     * 保存或更新AI配置
     */
    public boolean saveOrUpdateConfig(AiConfig config) {
        if (config.getId() == null) {
            config.setCreateTime(LocalDateTime.now());
        }
        config.setUpdateTime(LocalDateTime.now());
        return this.saveOrUpdate(config);
    }
    
    /**
     * 启用配置
     */
    public boolean enableConfig(Long id) {
        AiConfig config = this.getById(id);
        if (config != null) {
            config.setEnabled(true);
            config.setUpdateTime(LocalDateTime.now());
            return this.updateById(config);
        }
        return false;
    }
    
    /**
     * 禁用配置
     */
    public boolean disableConfig(Long id) {
        AiConfig config = this.getById(id);
        if (config != null) {
            config.setEnabled(false);
            config.setUpdateTime(LocalDateTime.now());
            return this.updateById(config);
        }
        return false;
    }
    
    /**
     * 测试AI配置连接
     */
    public boolean testConnection(Long id) {
        AiConfig config = this.getById(id);
        if (config == null) {
            return false;
        }
        
        try {
            // 这里可以添加实际的连接测试逻辑
            // 比如发送一个简单的测试请求到AI API
            log.info("测试AI配置连接: {}", config.getConfigName());
            return true;
        } catch (Exception e) {
            log.error("AI配置连接测试失败: {}", e.getMessage());
            return false;
        }
    }
}