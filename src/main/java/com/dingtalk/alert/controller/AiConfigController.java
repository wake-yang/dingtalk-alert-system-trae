package com.dingtalk.alert.controller;

import com.dingtalk.alert.entity.AiConfig;
import com.dingtalk.alert.service.AiConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI配置控制器
 * @author system
 * @date 2024-01-01
 */
@Slf4j
@Controller
@RequestMapping("/ai-config")
public class AiConfigController {
    
    @Autowired
    private AiConfigService aiConfigService;
    
    /**
     * AI配置管理页面
     */
    @GetMapping
    public String index(Model model) {
        List<AiConfig> configs = aiConfigService.list();
        model.addAttribute("configs", configs);
        return "ai-config";
    }
    
    /**
     * 获取所有AI配置
     */
    @GetMapping("/list")
    @ResponseBody
    public Map<String, Object> list() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<AiConfig> configs = aiConfigService.list();
            result.put("success", true);
            result.put("data", configs);
        } catch (Exception e) {
            log.error("获取AI配置列表失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "获取AI配置列表失败: " + e.getMessage());
        }
        return result;
    }
    
    /**
     * 获取单个AI配置
     */
    @GetMapping("/{id}")
    @ResponseBody
    public Map<String, Object> getById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            AiConfig config = aiConfigService.getById(id);
            if (config != null) {
                result.put("success", true);
                result.put("data", config);
            } else {
                result.put("success", false);
                result.put("message", "AI配置不存在");
            }
        } catch (Exception e) {
            log.error("获取AI配置失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "获取AI配置失败: " + e.getMessage());
        }
        return result;
    }
    
    /**
     * 保存或更新AI配置
     */
    @PostMapping("/save")
    @ResponseBody
    public Map<String, Object> save(@RequestBody AiConfig config) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 数据验证
            if (config.getConfigName() == null || config.getConfigName().trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "配置名称不能为空");
                return result;
            }
            
            if (config.getModelName() == null || config.getModelName().trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "模型名称不能为空");
                return result;
            }
            
            if (config.getApiKey() == null || config.getApiKey().trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "API密钥不能为空");
                return result;
            }
            
            if (config.getApiUrl() == null || config.getApiUrl().trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "API地址不能为空");
                return result;
            }
            
            // 设置默认值
            if (config.getTimeout() == null) {
                config.setTimeout(30);
            }
            if (config.getMaxRetries() == null) {
                config.setMaxRetries(3);
            }
            if (config.getEnabled() == null) {
                config.setEnabled(true);
            }
            if (config.getTemperature() == null) {
                config.setTemperature(0.7);
            }
            if (config.getMaxTokens() == null) {
                config.setMaxTokens(2000);
            }
            
            boolean success = aiConfigService.saveOrUpdateConfig(config);
            if (success) {
                result.put("success", true);
                result.put("message", "保存成功");
            } else {
                result.put("success", false);
                result.put("message", "保存失败");
            }
        } catch (Exception e) {
            log.error("保存AI配置失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "保存失败: " + e.getMessage());
        }
        return result;
    }
    
    /**
     * 删除AI配置
     */
    @DeleteMapping("/{id}")
    @ResponseBody
    public Map<String, Object> delete(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean success = aiConfigService.removeById(id);
            if (success) {
                result.put("success", true);
                result.put("message", "删除成功");
            } else {
                result.put("success", false);
                result.put("message", "删除失败");
            }
        } catch (Exception e) {
            log.error("删除AI配置失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "删除失败: " + e.getMessage());
        }
        return result;
    }
    
    /**
     * 启用AI配置
     */
    @PostMapping("/enable/{id}")
    @ResponseBody
    public Map<String, Object> enable(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean success = aiConfigService.enableConfig(id);
            if (success) {
                result.put("success", true);
                result.put("message", "启用成功");
            } else {
                result.put("success", false);
                result.put("message", "启用失败");
            }
        } catch (Exception e) {
            log.error("启用AI配置失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "启用失败: " + e.getMessage());
        }
        return result;
    }
    
    /**
     * 禁用AI配置
     */
    @PostMapping("/disable/{id}")
    @ResponseBody
    public Map<String, Object> disable(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean success = aiConfigService.disableConfig(id);
            if (success) {
                result.put("success", true);
                result.put("message", "禁用成功");
            } else {
                result.put("success", false);
                result.put("message", "禁用失败");
            }
        } catch (Exception e) {
            log.error("禁用AI配置失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "禁用失败: " + e.getMessage());
        }
        return result;
    }
    
    /**
     * 测试AI配置连接
     */
    @PostMapping("/test/{id}")
    @ResponseBody
    public Map<String, Object> testConnection(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean success = aiConfigService.testConnection(id);
            if (success) {
                result.put("success", true);
                result.put("message", "连接测试成功");
            } else {
                result.put("success", false);
                result.put("message", "连接测试失败");
            }
        } catch (Exception e) {
            log.error("AI配置连接测试失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "连接测试失败: " + e.getMessage());
        }
        return result;
    }
}