package com.dingtalk.alert.service;

import com.dingtalk.alert.entity.AiConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * AI分析服务类
 * @author system
 * @date 2024-01-01
 */
@Slf4j
@Service
public class AiAnalysisService {
    
    @Autowired
    private AiConfigService aiConfigService;
    
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    
    public AiAnalysisService() {
        this.restTemplate = new RestTemplate();
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * 使用AI分析SQL性能
     * @param sql 原始SQL语句
     * @param explainResult EXPLAIN执行结果
     * @param executionTime 执行时间
     * @param returnRows 返回行数
     * @return AI分析结果
     */
    public Map<String, Object> analyzeSqlPerformance(String sql, List<Map<String, Object>> explainResult, 
                                                           long executionTime, int returnRows) {
        Map<String, Object> result = new HashMap<>();
        result.put("warnings", new ArrayList<String>());
        result.put("suggestions", new ArrayList<String>());
        result.put("modelName", "默认分析");
        
        try {
            AiConfig config = aiConfigService.getEnabledConfig();
            if (config == null) {
                log.warn("未找到启用的AI配置，使用默认分析逻辑");
                Map<String, List<String>> defaultResult = getDefaultAnalysis(explainResult, executionTime, returnRows);
                result.put("warnings", defaultResult.get("warnings"));
                result.put("suggestions", defaultResult.get("suggestions"));
                return result;
            }
            
            String prompt = buildAnalysisPrompt(sql, explainResult, executionTime, returnRows, config.getSystemPrompt());
            String aiResponse = callAiApi(config, prompt);
            
            if (aiResponse != null && !aiResponse.trim().isEmpty()) {
                Map<String, List<String>> aiResult = parseAiResponse(aiResponse);
                result.put("warnings", aiResult.get("warnings"));
                result.put("suggestions", aiResult.get("suggestions"));
                result.put("modelName", config.getModelName());
                return result;
            } else {
                log.warn("AI响应为空，使用默认分析逻辑");
                Map<String, List<String>> defaultResult = getDefaultAnalysis(explainResult, executionTime, returnRows);
                result.put("warnings", defaultResult.get("warnings"));
                result.put("suggestions", defaultResult.get("suggestions"));
                return result;
            }
            
        } catch (Exception e) {
            log.error("AI分析失败，使用默认分析逻辑: {}", e.getMessage());
            Map<String, List<String>> defaultResult = getDefaultAnalysis(explainResult, executionTime, returnRows);
            result.put("warnings", defaultResult.get("warnings"));
            result.put("suggestions", defaultResult.get("suggestions"));
            return result;
        }
    }
    
    /**
     * 构建AI分析提示词
     */
    private String buildAnalysisPrompt(String sql, List<Map<String, Object>> explainResult, 
                                     long executionTime, int returnRows, String systemPrompt) {
        StringBuilder prompt = new StringBuilder();
        
        // 系统提示词
        if (systemPrompt != null && !systemPrompt.trim().isEmpty()) {
            prompt.append(systemPrompt).append("\n\n");
        } else {
            prompt.append("你是一个专业的数据库性能分析专家。请分析以下SQL查询的性能，并提供具体的警告和优化建议。\n\n");
        }
        
        // SQL语句
        prompt.append("SQL语句:\n```sql\n").append(sql).append("\n```\n\n");
        
        // 执行信息
        prompt.append("执行信息:\n");
        prompt.append("- 执行时间: ").append(executionTime).append("ms\n");
        prompt.append("- 返回行数: ").append(returnRows).append("行\n\n");
        
        // EXPLAIN结果
        prompt.append("EXPLAIN执行计划:\n");
        if (explainResult != null && !explainResult.isEmpty()) {
            prompt.append("```json\n");
            try {
                prompt.append(objectMapper.writeValueAsString(explainResult));
            } catch (Exception e) {
                prompt.append(explainResult.toString());
            }
            prompt.append("\n```\n\n");
        } else {
            prompt.append("无EXPLAIN数据\n\n");
        }
        
        // 要求格式
        prompt.append("请按照以下JSON格式返回分析结果:\n");
        prompt.append("{\n");
        prompt.append("  \"warnings\": [\"警告信息1\", \"警告信息2\"],\n");
        prompt.append("  \"suggestions\": [\"优化建议1\", \"优化建议2\"]\n");
        prompt.append("}\n\n");
        prompt.append("注意：\n");
        prompt.append("1. 请提供具体、可操作的建议\n");
        prompt.append("2. 警告应该指出具体的性能问题\n");
        prompt.append("3. 建议应该包含具体的优化方案\n");
        prompt.append("4. 只返回JSON格式的结果，不要包含其他文字说明");
        
        return prompt.toString();
    }
    
    /**
     * 调用AI API
     */
    private String callAiApi(AiConfig config, String prompt) {
        try {
            // 构建请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(config.getApiKey());
            
            // 构建请求体（适配OpenAI格式）
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", config.getModelName());
            requestBody.put("temperature", config.getTemperature() != null ? config.getTemperature() : 0.7);
            requestBody.put("max_tokens", config.getMaxTokens() != null ? config.getMaxTokens() : 2000);
            
            List<Map<String, String>> messages = new ArrayList<>();
            Map<String, String> message = new HashMap<>();
            message.put("role", "user");
            message.put("content", prompt);
            messages.add(message);
            requestBody.put("messages", messages);
            
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);
            
            // 打印请求信息
            log.info("=== AI API 请求信息 ===");
            log.info("请求URL: {}", config.getApiUrl());
            log.info("使用模型: {}", config.getModelName());
            log.info("配置名称: {}", config.getConfigName());
            log.info("请求参数: temperature={}, max_tokens={}", 
                config.getTemperature() != null ? config.getTemperature() : 0.7,
                config.getMaxTokens() != null ? config.getMaxTokens() : 2000);
            try {
                String requestJson = objectMapper.writeValueAsString(requestBody);
                log.info("请求体: {}", requestJson);
            } catch (Exception e) {
                log.warn("无法序列化请求体: {}", e.getMessage());
            }
            
            // 发送请求
            long startTime = System.currentTimeMillis();
            ResponseEntity<String> response = restTemplate.exchange(
                config.getApiUrl(),
                HttpMethod.POST,
                entity,
                String.class
            );
            long endTime = System.currentTimeMillis();
            
            // 打印响应信息
            log.info("=== AI API 响应信息 ===");
            log.info("响应状态码: {}", response.getStatusCode());
            log.info("响应时间: {}ms", endTime - startTime);
            log.info("响应头: {}", response.getHeaders());
            log.info("响应体: {}", response.getBody());
            
            if (response.getStatusCode() == HttpStatus.OK) {
                String content = extractContentFromResponse(response.getBody());
                log.info("提取的内容: {}", content);
                return content;
            } else {
                log.error("AI API调用失败，状态码: {}", response.getStatusCode());
                return null;
            }
            
        } catch (Exception e) {
            log.error("调用AI API异常: {}", e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 从AI响应中提取内容
     */
    private String extractContentFromResponse(String responseBody) {
        try {
            JsonNode jsonNode = objectMapper.readTree(responseBody);
            JsonNode choices = jsonNode.get("choices");
            if (choices != null && choices.isArray() && choices.size() > 0) {
                JsonNode firstChoice = choices.get(0);
                JsonNode message = firstChoice.get("message");
                if (message != null) {
                    JsonNode content = message.get("content");
                    if (content != null) {
                        return content.asText();
                    }
                }
            }
            return null;
        } catch (Exception e) {
            log.error("解析AI响应失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 解析AI响应
     */
    private Map<String, List<String>> parseAiResponse(String aiResponse) {
        Map<String, List<String>> result = new HashMap<>();
        result.put("warnings", new ArrayList<>());
        result.put("suggestions", new ArrayList<>());
        
        try {
            // 尝试提取JSON部分
            String jsonStr = extractJsonFromText(aiResponse);
            JsonNode jsonNode = objectMapper.readTree(jsonStr);
            
            // 解析warnings
            JsonNode warnings = jsonNode.get("warnings");
            if (warnings != null && warnings.isArray()) {
                List<String> warningList = new ArrayList<>();
                for (JsonNode warning : warnings) {
                    warningList.add(warning.asText());
                }
                result.put("warnings", warningList);
            }
            
            // 解析suggestions
            JsonNode suggestions = jsonNode.get("suggestions");
            if (suggestions != null && suggestions.isArray()) {
                List<String> suggestionList = new ArrayList<>();
                for (JsonNode suggestion : suggestions) {
                    suggestionList.add(suggestion.asText());
                }
                result.put("suggestions", suggestionList);
            }
            
        } catch (Exception e) {
            log.error("解析AI响应JSON失败: {}", e.getMessage());
            // 如果JSON解析失败，尝试简单的文本解析
            return parseTextResponse(aiResponse);
        }
        
        return result;
    }
    
    /**
     * 从文本中提取JSON
     */
    private String extractJsonFromText(String text) {
        // 查找第一个{和最后一个}
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start != -1 && end != -1 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
    
    /**
     * 简单的文本解析（备用方案）
     */
    private Map<String, List<String>> parseTextResponse(String text) {
        Map<String, List<String>> result = new HashMap<>();
        List<String> warnings = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        
        // 简单的关键词匹配
        String[] lines = text.split("\n");
        for (String line : lines) {
            line = line.trim();
            if (line.contains("警告") || line.contains("warning") || line.contains("问题")) {
                warnings.add(line);
            } else if (line.contains("建议") || line.contains("suggestion") || line.contains("优化")) {
                suggestions.add(line);
            }
        }
        
        result.put("warnings", warnings);
        result.put("suggestions", suggestions);
        return result;
    }
    
    /**
     * 默认分析逻辑（当AI不可用时使用）
     */
    private Map<String, List<String>> getDefaultAnalysis(List<Map<String, Object>> explainResult, 
                                                        long executionTime, int returnRows) {
        Map<String, List<String>> result = new HashMap<>();
        List<String> warnings = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();
        
        // 执行时间评估
        if (executionTime > 5000) {
            warnings.add("SQL执行时间过长(" + executionTime + "ms)");
            suggestions.add("建议优化查询语句或添加适当索引");
        } else if (executionTime > 1000) {
            warnings.add("SQL执行时间较长(" + executionTime + "ms)");
            suggestions.add("可以考虑进一步优化查询性能");
        }
        
        // 返回行数评估
        if (returnRows > 1000) {
            warnings.add("查询返回行数较多(" + returnRows + "行)");
            suggestions.add("建议添加LIMIT限制或优化查询条件");
        }
        
        // EXPLAIN结果分析
        if (explainResult != null && !explainResult.isEmpty()) {
            for (Map<String, Object> row : explainResult) {
                Object type = row.get("type");
                Object rows = row.get("rows");
                Object key = row.get("key");
                Object possibleKeys = row.get("possible_keys");
                Object extra = row.get("Extra");
                
                if (type != null && "ALL".equals(type.toString().toUpperCase())) {
                    warnings.add("检测到全表扫描(type=ALL)，可能影响性能");
                    suggestions.add("建议为查询条件字段添加索引");
                }
                
                if (rows != null) {
                    try {
                        long rowCount = Long.parseLong(rows.toString());
                        if (rowCount > 10000) {
                            warnings.add("预计扫描行数过多(" + rowCount + "行)，可能影响性能");
                            suggestions.add("建议优化查询条件，减少扫描行数");
                        }
                    } catch (NumberFormatException ignored) {}
                }
                
                if (extra != null) {
                    String extraInfo = extra.toString().toLowerCase();
                    if (extraInfo.contains("using filesort")) {
                        warnings.add("检测到文件排序(Using filesort)，可能影响性能");
                        suggestions.add("考虑为ORDER BY字段添加索引");
                    }
                    if (extraInfo.contains("using temporary")) {
                        warnings.add("检测到使用临时表(Using temporary)，可能影响性能");
                        suggestions.add("优化GROUP BY或DISTINCT查询");
                    }
                }
            }
        }
        
        result.put("warnings", warnings);
        result.put("suggestions", suggestions);
        return result;
    }
}