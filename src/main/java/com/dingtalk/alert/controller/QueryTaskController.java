package com.dingtalk.alert.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dingtalk.alert.entity.AlertTemplate;
import com.dingtalk.alert.entity.DatabaseConfig;
import com.dingtalk.alert.entity.QueryTask;
import com.dingtalk.alert.service.AlertTemplateService;
import com.dingtalk.alert.service.DatabaseConfigService;
import com.dingtalk.alert.service.DatabaseService;
import com.dingtalk.alert.dto.SqlPerformanceRequestDTO;
import com.dingtalk.alert.dto.SqlPerformanceAnalysisDTO;
import com.dingtalk.alert.service.QueryTaskService;
import com.dingtalk.alert.service.SchedulerService;
import com.dingtalk.alert.dto.QueryTaskListDTO;
import com.dingtalk.alert.dto.ExportTaskRequestDTO;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.quartz.CronExpression;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 查询任务控制器
 * 
 * @author system
 * @since 2024-01-01
 */
@Slf4j
@RestController
@RequestMapping("/api/task")
public class QueryTaskController {

    @Autowired
    private QueryTaskService queryTaskService;

    @Autowired
    private SchedulerService schedulerService;
    
    @Autowired
    private AlertTemplateService alertTemplateService;

    @Autowired
    private DatabaseConfigService databaseConfigService;
    
    @Autowired
    private DatabaseService databaseService;
    
    // 简单的内存缓存，避免频繁查询
    private volatile Long cachedCount = null;
    private volatile long lastCountCacheTime = 0;
    private static final long CACHE_DURATION = 30000; // 30秒缓存

    /**
     * 获取查询任务总数
     */
    @GetMapping("/count")
    public Map<String, Object> count() {
        Map<String, Object> result = new HashMap<>();
        try {
            // 使用缓存优化性能
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastCountCacheTime < CACHE_DURATION && cachedCount != null) {
                result.put("success", true);
                result.put("data", cachedCount);
                return result;
            }
            
            long count = queryTaskService.count();
            cachedCount = count;
            lastCountCacheTime = currentTime;
            
            result.put("success", true);
            result.put("data", count);
        } catch (Exception e) {
            log.error("查询查询任务总数失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 分页查询查询任务
     */
    @GetMapping("/list")
    public Map<String, Object> list(@RequestParam(defaultValue = "1") long current,
                                   @RequestParam(defaultValue = "10") long size,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) String status,
                                   @RequestParam(required = false) Long databaseId) {
        Map<String, Object> result = new HashMap<>();
        try {
            Page<QueryTask> page = new Page<>(current, size);
            IPage<QueryTask> pageResult = queryTaskService.pageWithFilters(page, keyword, status, databaseId);
            
            // 转换为DTO对象
            List<QueryTaskListDTO> dtoList = pageResult.getRecords().stream()
                .map(this::convertToListDTO)
                .collect(Collectors.toList());
            
            // 构建分页结果
            IPage<QueryTaskListDTO> dtoPageResult = new Page<>(current, size, pageResult.getTotal());
            dtoPageResult.setRecords(dtoList);
            
            result.put("success", true);
            result.put("data", dtoPageResult);
        } catch (Exception e) {
            log.error("查询查询任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    private QueryTaskListDTO convertToListDTO(QueryTask task) {
        QueryTaskListDTO dto = new QueryTaskListDTO();
        dto.setId(task.getId());
        dto.setTaskName(task.getTaskName());
        dto.setCronExpression(task.getCronExpression());
        dto.setEnabled(task.getEnabled());
        dto.setLastExecuteTime(task.getLastExecuteTime());
        dto.setNextExecuteTime(task.getNextExecuteTime());
        dto.setExecuteCount(task.getExecuteCount());
        dto.setSuccessCount(task.getSuccessCount());
        dto.setFailureCount(task.getFailureCount());
        dto.setRemark(task.getRemark());
        dto.setCreateTime(task.getCreateTime());
        dto.setUpdateTime(task.getUpdateTime());
        
        // 添加任务状态信息
        String status = schedulerService.getTaskStatus(task.getId());
        dto.setStatus(status);
        
        // 获取数据库配置名称
        if (task.getDatabaseConfigId() != null) {
            DatabaseConfig dbConfig = databaseConfigService.getById(task.getDatabaseConfigId());
            if (dbConfig != null) {
                dto.setDatabaseConfigName(dbConfig.getConfigName());
            }
        }
        
        return dto;
    }

    /**
     * 获取所有启用的查询任务
     */
    @GetMapping("/enabled")
    public Map<String, Object> getEnabledTasks() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<QueryTask> tasks = queryTaskService.getEnabledTasks();
            result.put("success", true);
            result.put("data", tasks);
        } catch (Exception e) {
            log.error("查询启用的查询任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 导出所有任务配置
     * @param format 导出格式，支持 json 和 excel，默认为 json
     */
    @PostMapping("/export")
    public ResponseEntity<byte[]> exportTasks(@RequestBody ExportTaskRequestDTO request) {
        try {
            List<QueryTask> tasks;
            
            // 根据是否提供taskIds来决定导出范围
            if (request.getTaskIds() != null && !request.getTaskIds().isEmpty()) {
                // 导出指定的任务
                tasks = queryTaskService.listByIds(request.getTaskIds());
                log.info("导出指定任务，数量: {}", tasks.size());
            } else {
                // 导出所有任务
                tasks = queryTaskService.list();
                log.info("导出所有任务，数量: {}", tasks.size());
            }
            
            if ("excel".equalsIgnoreCase(request.getFormat())) {
                return exportTasksAsExcel(tasks);
            } else {
                return exportTasksAsJson(tasks);
            }
                
        } catch (Exception e) {
            log.error("导出任务配置失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(("导出失败: " + e.getMessage()).getBytes());
        }
    }
    
    /**
     * 兼容旧版本的GET接口
     */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportTasksLegacy(@RequestParam(defaultValue = "json") String format) {
        ExportTaskRequestDTO request = new ExportTaskRequestDTO();
        request.setFormat(format);
        return exportTasks(request);
    }
    
    /**
     * 导出任务配置为JSON格式
     */
    private ResponseEntity<byte[]> exportTasksAsJson(List<QueryTask> tasks) throws Exception {
        // 构建导出数据
        Map<String, Object> exportData = new HashMap<>();
        exportData.put("exportTime", LocalDateTime.now());
        exportData.put("version", "1.0");
        exportData.put("taskCount", tasks.size());
        exportData.put("tasks", tasks);
        
        // 转换为JSON
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        
        byte[] jsonBytes = objectMapper.writeValueAsBytes(exportData);
        
        // 设置响应头
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        responseHeaders.setContentDispositionFormData("attachment", 
            "query_tasks_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".json");
        
        return ResponseEntity.ok()
            .headers(responseHeaders)
            .body(jsonBytes);
    }
    
    /**
     * 导出任务配置为Excel格式
     */
    private ResponseEntity<byte[]> exportTasksAsExcel(List<QueryTask> tasks) throws IOException {
        // 创建工作簿
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("查询任务配置");
        
        // 创建标题行
        Row headerRow = sheet.createRow(0);
        String[] headers = {
            "任务ID", "任务名称", "SQL语句", "数据库配置ID", "数据库配置名称", 
            "告警模板ID", "告警模板名称", "Cron表达式", "是否启用", "任务状态", 
            "告警条件", "阈值", "结果模式", "目标字段", "结果格式", 
            "阈值模式", "阈值字段", "钉钉配置ID", "@所有人", "@手机号", 
            "钉钉模式", "模板模式", "执行次数", "成功次数", "失败次数", 
            "最后执行时间", "下次执行时间", "创建时间", "更新时间", "备注"
        };
        
        // 设置标题样式
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
        
        // 填充数据
        for (int i = 0; i < tasks.size(); i++) {
            QueryTask task = tasks.get(i);
            Row row = sheet.createRow(i + 1);
            
            row.createCell(0).setCellValue(task.getId() != null ? task.getId().toString() : "");
            row.createCell(1).setCellValue(task.getTaskName() != null ? task.getTaskName() : "");
            row.createCell(2).setCellValue(task.getSqlContent() != null ? task.getSqlContent() : "");
            row.createCell(3).setCellValue(task.getDatabaseConfigId() != null ? task.getDatabaseConfigId().toString() : "");
            
            // 获取数据库配置名称
            String dbConfigName = "";
            if (task.getDatabaseConfigId() != null) {
                DatabaseConfig dbConfig = databaseConfigService.getById(task.getDatabaseConfigId());
                if (dbConfig != null) {
                    dbConfigName = dbConfig.getConfigName();
                }
            }
            row.createCell(4).setCellValue(dbConfigName);
            
            row.createCell(5).setCellValue(task.getAlertTemplateId() != null ? task.getAlertTemplateId().toString() : "");
            
            // 获取告警模板名称
            String templateName = "";
            if (task.getAlertTemplateId() != null) {
                AlertTemplate template = alertTemplateService.getById(task.getAlertTemplateId());
                if (template != null) {
                    templateName = template.getTemplateName();
                }
            }
            row.createCell(6).setCellValue(templateName);
            
            row.createCell(7).setCellValue(task.getCronExpression() != null ? task.getCronExpression() : "");
            row.createCell(8).setCellValue(task.getEnabled() != null && task.getEnabled() ? "是" : "否");
            row.createCell(9).setCellValue(task.getStatus() != null ? task.getStatus() : "");
            row.createCell(10).setCellValue(task.getAlertCondition() != null ? task.getAlertCondition() : "");
            row.createCell(11).setCellValue(task.getThreshold() != null ? task.getThreshold().toString() : "");
            row.createCell(12).setCellValue(task.getResultMode() != null ? task.getResultMode() : "");
            row.createCell(13).setCellValue(task.getTargetField() != null ? task.getTargetField() : "");
            row.createCell(14).setCellValue(task.getResultFormat() != null ? task.getResultFormat() : "");
            row.createCell(15).setCellValue(task.getThresholdMode() != null ? task.getThresholdMode() : "");
            row.createCell(16).setCellValue(task.getThresholdField() != null ? task.getThresholdField() : "");
            row.createCell(17).setCellValue(task.getDingtalkConfigId() != null ? task.getDingtalkConfigId().toString() : "");
            row.createCell(18).setCellValue(task.getAtAll() != null && task.getAtAll() ? "是" : "否");
            row.createCell(19).setCellValue(task.getAtMobiles() != null ? task.getAtMobiles() : "");
            row.createCell(20).setCellValue(task.getDingtalkMode() != null ? task.getDingtalkMode() : "");
            row.createCell(21).setCellValue(task.getTemplateMode() != null ? task.getTemplateMode() : "");
            row.createCell(22).setCellValue(task.getExecuteCount() != null ? task.getExecuteCount().toString() : "");
            row.createCell(23).setCellValue(task.getSuccessCount() != null ? task.getSuccessCount().toString() : "");
            row.createCell(24).setCellValue(task.getFailureCount() != null ? task.getFailureCount().toString() : "");
            row.createCell(25).setCellValue(task.getLastExecuteTime() != null ? task.getLastExecuteTime().toString() : "");
            row.createCell(26).setCellValue(task.getNextExecuteTime() != null ? task.getNextExecuteTime().toString() : "");
            row.createCell(27).setCellValue(task.getCreateTime() != null ? task.getCreateTime().toString() : "");
            row.createCell(28).setCellValue(task.getUpdateTime() != null ? task.getUpdateTime().toString() : "");
            row.createCell(29).setCellValue(task.getRemark() != null ? task.getRemark() : "");
        }
        
        // 自动调整列宽
        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }
        
        // 转换为字节数组
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        
        byte[] excelBytes = outputStream.toByteArray();
        outputStream.close();
        
        // 设置响应头
        HttpHeaders excelHeaders = new HttpHeaders();
        excelHeaders.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        excelHeaders.setContentDispositionFormData("attachment", 
            "query_tasks_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx");
        
        return ResponseEntity.ok()
            .headers(excelHeaders)
            .body(excelBytes);
    }

    /**
     * 根据ID查询查询任务
     */
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            QueryTask task = queryTaskService.getById(id);
            if (task != null) {
                String status = schedulerService.getTaskStatus(task.getId());
                task.setStatus(status);
                
                // 如果是自定义模板，从告警模板表中获取自定义模板信息
                if ("custom".equals(task.getTemplateMode()) && task.getAlertTemplateId() != null) {
                    AlertTemplate customTemplate = alertTemplateService.getById(task.getAlertTemplateId());
                    if (customTemplate != null && customTemplate.getIsCustom()) {
                        Map<String, Object> customTemplateData = new HashMap<>();
                        customTemplateData.put("templateName", customTemplate.getTemplateName());
                        customTemplateData.put("templateType", customTemplate.getTemplateType());
                        customTemplateData.put("templateContent", customTemplate.getTemplateContent());
                        task.setCustomTemplateData(customTemplateData);
                    }
                }
            }
            result.put("success", true);
            result.put("data", task);
        } catch (Exception e) {
            log.error("查询查询任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 保存查询任务
     */
    @PostMapping("/save")
    public Map<String, Object> save(@RequestBody QueryTask task) {
        return createTask(task);
    }

    /**
     * 创建查询任务 (RESTful POST方法)
     */
    @PostMapping
    public Map<String, Object> createTask(@RequestBody QueryTask task) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 验证任务对象不为空
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务对象不能为空");
                return result;
            }
            
            // 验证Cron表达式
            if (task.getCronExpression() == null || !schedulerService.isValidCronExpression(task.getCronExpression())) {
                result.put("success", false);
                result.put("message", "Cron表达式格式错误");
                return result;
            }
            
            // 验证任务配置
            Map<String, Object> validateResult = queryTaskService.validateTask(task);
            if (!(Boolean) validateResult.get("valid")) {
                result.put("success", false);
                result.put("message", validateResult.get("message"));
                return result;
            }
            
            // 处理自定义模板
            if ("custom".equals(task.getTemplateMode()) && task.getCustomTemplateData() != null && !task.getCustomTemplateData().isEmpty()) {
                // 创建自定义告警模板
                AlertTemplate customTemplate = new AlertTemplate();
                customTemplate.setTemplateName((String) task.getCustomTemplateData().get("templateName"));
                customTemplate.setTemplateType((String) task.getCustomTemplateData().get("templateType"));
                customTemplate.setTemplateContent((String) task.getCustomTemplateData().get("templateContent"));
                customTemplate.setEnabled(true);
                customTemplate.setIsCustom(true);
                customTemplate.setRemark("任务自定义模板");
                
                // 保存自定义模板
                boolean templateSaved = alertTemplateService.save(customTemplate);
                if (!templateSaved) {
                    result.put("success", false);
                    result.put("message", "保存自定义模板失败");
                    return result;
                }
                
                // 设置任务关联的模板ID
                task.setAlertTemplateId(customTemplate.getId());
                
                // 更新模板的关联任务ID
                customTemplate.setTaskId(task.getId());
                alertTemplateService.updateById(customTemplate);
            }
            
            // 在创建任务时设置一致的状态
            // 设置初始值
            task.setExecuteCount(0);
            task.setSuccessCount(0);
            task.setFailureCount(0);
            task.setStatus("stopped");  // 改为小写，与前端保持一致
            task.setEnabled(false);     // 新建任务默认未启用
            
            boolean success = queryTaskService.save(task);
            
            // 如果是自定义模板，需要在任务保存后更新模板的关联任务ID
            if (success && "custom".equals(task.getTemplateMode()) && task.getAlertTemplateId() != null) {
                AlertTemplate template = alertTemplateService.getById(task.getAlertTemplateId());
                if (template != null && template.getIsCustom()) {
                    template.setTaskId(task.getId());
                    alertTemplateService.updateById(template);
                }
            }
            if (success && task.getEnabled() != null && task.getEnabled()) {
                // 调度任务
                schedulerService.scheduleTask(task);
            }
            
            result.put("success", success);
            result.put("message", success ? "保存成功" : "保存失败");
        } catch (Exception e) {
            log.error("保存查询任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 更新查询任务
     */
    @PostMapping("/update")
    public Map<String, Object> update(@RequestBody QueryTask task) {
        return updateTask(task);
    }

    /**
     * 更新查询任务 (RESTful PUT方法)
     */
    @PutMapping("/{id}")
    public Map<String, Object> updateTask(@PathVariable Long id, @RequestBody QueryTask task) {
        task.setId(id); // 确保ID正确设置
        return updateTask(task);
    }

    /**
     * 更新查询任务的通用方法
     */
    private Map<String, Object> updateTask(QueryTask task) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 验证任务对象不为空
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务对象不能为空");
                return result;
            }
            
            // 验证任务ID不为空
            if (task.getId() == null) {
                result.put("success", false);
                result.put("message", "任务ID不能为空");
                return result;
            }
            
            // 验证Cron表达式
            if (task.getCronExpression() == null || !schedulerService.isValidCronExpression(task.getCronExpression())) {
                result.put("success", false);
                result.put("message", "Cron表达式格式错误");
                return result;
            }
            
            // 验证任务配置
            Map<String, Object> validateResult = queryTaskService.validateTask(task);
            if (!(Boolean) validateResult.get("valid")) {
                result.put("success", false);
                result.put("message", validateResult.get("message"));
                return result;
            }
            
            // 获取原任务信息
            QueryTask originalTask = queryTaskService.getById(task.getId());
            if (originalTask == null) {
                result.put("success", false);
                result.put("message", "任务不存在");
                return result;
            }
            
            // 处理自定义模板
            if ("custom".equals(task.getTemplateMode()) && task.getCustomTemplateData() != null && !task.getCustomTemplateData().isEmpty()) {
                // 检查是否已有自定义模板
                AlertTemplate existingTemplate = null;
                if (originalTask.getAlertTemplateId() != null) {
                    existingTemplate = alertTemplateService.getById(originalTask.getAlertTemplateId());
                }
                
                if (existingTemplate != null && existingTemplate.getIsCustom() && task.getId().equals(existingTemplate.getTaskId())) {
                    // 更新现有自定义模板
                    existingTemplate.setTemplateName((String) task.getCustomTemplateData().get("templateName"));
                    existingTemplate.setTemplateType((String) task.getCustomTemplateData().get("templateType"));
                    existingTemplate.setTemplateContent((String) task.getCustomTemplateData().get("templateContent"));
                    alertTemplateService.updateById(existingTemplate);
                    task.setAlertTemplateId(existingTemplate.getId());
                } else {
                    // 创建新的自定义模板
                    AlertTemplate customTemplate = new AlertTemplate();
                    customTemplate.setTemplateName((String) task.getCustomTemplateData().get("templateName"));
                    customTemplate.setTemplateType((String) task.getCustomTemplateData().get("templateType"));
                    customTemplate.setTemplateContent((String) task.getCustomTemplateData().get("templateContent"));
                    customTemplate.setEnabled(true);
                    customTemplate.setIsCustom(true);
                    customTemplate.setTaskId(task.getId());
                    customTemplate.setRemark("任务自定义模板");
                    
                    boolean templateSaved = alertTemplateService.save(customTemplate);
                    if (!templateSaved) {
                        result.put("success", false);
                        result.put("message", "保存自定义模板失败");
                        return result;
                    }
                    
                    task.setAlertTemplateId(customTemplate.getId());
                }
            } else if ("existing".equals(task.getTemplateMode())) {
                // 如果从自定义模板切换到现有模板，删除原自定义模板
                if (originalTask.getAlertTemplateId() != null) {
                    AlertTemplate originalTemplate = alertTemplateService.getById(originalTask.getAlertTemplateId());
                    if (originalTemplate != null && originalTemplate.getIsCustom() && task.getId().equals(originalTemplate.getTaskId())) {
                        alertTemplateService.removeById(originalTemplate.getId());
                    }
                }
            }
            
            // 处理钉钉配置
            // 处理钉钉配置
            if ("custom".equals(task.getDingtalkMode())) {
                // 使用自定义配置
                if (task.getCustomDingtalkData() != null && !task.getCustomDingtalkData().isEmpty()) {
                    task.setDingtalkConfigId(null); // 清除已选的配置ID
                } else {
                    result.put("success", false);
                    result.put("message", "自定义钉钉配置数据不能为空");
                    return result;
                }
            } else if ("existing".equals(task.getDingtalkMode())) {
                // 使用现有配置
                if (task.getDingtalkConfigId() == null) {
                    result.put("success", false);
                    result.put("message", "请选择钉钉配置");
                    return result;
                }
                task.setCustomDingtalkData(null); // 清除自定义配置数据
            } else {
                // 如果没有指定模式，默认清除所有钉钉配置
                task.setDingtalkConfigId(null);
                task.setCustomDingtalkData(null);
            }

            boolean success = queryTaskService.updateById(task);
            if (success) {
                // 重新调度任务
                schedulerService.unscheduleTask(task.getId());
                if (task.getEnabled() != null && task.getEnabled()) {
                    schedulerService.scheduleTask(task);
                }
            }
            
            result.put("success", success);
            result.put("message", success ? "更新成功" : "更新失败");
        } catch (Exception e) {
            log.error("更新查询任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 删除查询任务
     */
    @PostMapping("/delete/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        return deleteTask(id);
    }

    /**
     * 删除查询任务 (RESTful DELETE方法)
     */
    @DeleteMapping("/{id}")
    public Map<String, Object> deleteTask(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 取消调度
            schedulerService.unscheduleTask(id);
            
            // 获取任务信息
            QueryTask task = queryTaskService.getById(id);
            if (task != null) {
                // 如果任务使用了自定义模板，需要一并删除
                if (task.getAlertTemplateId() != null) {
                    AlertTemplate template = alertTemplateService.getById(task.getAlertTemplateId());
                    if (template != null && template.getIsCustom() && id.equals(template.getTaskId())) {
                        alertTemplateService.removeById(template.getId());
                    }
                }
                
                // 逻辑删除任务
                task.setDeleted(true);
                task.setEnabled(false);
                boolean success = queryTaskService.removeById(task);
                result.put("success", success);
                result.put("message", success ? "删除成功" : "删除失败");
            } else {
                result.put("success", false);
                result.put("message", "任务不存在");
            }
        } catch (Exception e) {
            log.error("删除查询任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 启用/禁用任务
     */
    @PostMapping("/toggle/{id}")
    public Map<String, Object> toggleTask(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            QueryTask task = queryTaskService.getById(id);
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务不存在");
                return result;
            }
            
            boolean newEnabled = task.getEnabled() == null ? true : !task.getEnabled();
            task.setEnabled(newEnabled);
            
            boolean success = queryTaskService.updateById(task);
            if (success) {
                if (newEnabled) {
                    schedulerService.scheduleTask(task);
                } else {
                    schedulerService.unscheduleTask(id);
                }
            }
            
            result.put("success", success);
            result.put("message", success ? (newEnabled ? "启用成功" : "禁用成功") : "操作失败");
        } catch (Exception e) {
            log.error("切换任务状态失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 立即执行任务
     */
    @PostMapping("/execute/{id}")
    public Map<String, Object> executeTask(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean success = queryTaskService.executeTask(id);
            result.put("success", success);
            result.put("message", success ? "执行成功" : "执行失败");
        } catch (Exception e) {
            log.error("执行任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 立即执行任务 - RESTful风格
     */
    @PostMapping("/{id}/execute")
    public Map<String, Object> executeTaskRestful(@PathVariable Long id) {
        return executeTask(id);
    }

    /**
     * 启动任务
     */
    @PostMapping("/{id}/start")
    public Map<String, Object> startTask(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            QueryTask task = queryTaskService.getById(id);
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务不存在");
                return result;
            }
            
            // 启用任务并设置状态为运行中
            task.setEnabled(true);
            task.setStatus("running");
            
            // 计算下次执行时间
            try {
                CronExpression cronExpression = new CronExpression(task.getCronExpression());
                Date nextTime = cronExpression.getNextValidTimeAfter(new Date());
                if (nextTime != null) {
                    task.setNextExecuteTime(LocalDateTime.ofInstant(nextTime.toInstant(), ZoneId.systemDefault()));
                }
            } catch (Exception e) {
                log.warn("计算下次执行时间失败: {}", e.getMessage());
            }
            
            boolean success = queryTaskService.updateById(task);
            if (success) {
                schedulerService.scheduleTask(task);
            }
            
            result.put("success", success);
            result.put("message", success ? "任务启动成功" : "任务启动失败");
        } catch (Exception e) {
            log.error("启动任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 暂停任务
     */
    @PostMapping("/{id}/pause")
    public Map<String, Object> pauseTask(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 检查任务是否存在
            QueryTask task = queryTaskService.getById(id);
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务不存在");
                return result;
            }
            
            // 暂停调度器中的任务
            schedulerService.pauseTask(id);
            
            // 更新任务状态为暂停
            task.setStatus("paused");
            queryTaskService.updateById(task);
            
            result.put("success", true);
            result.put("message", "任务暂停成功");
        } catch (Exception e) {
            log.error("暂停任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 停止任务
     */
    @PostMapping("/{id}/stop")
    public Map<String, Object> stopTask(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 检查任务是否存在
            QueryTask task = queryTaskService.getById(id);
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务不存在");
                return result;
            }
            
            // 从调度器中移除任务
            schedulerService.removeTask(id);
            
            // 更新任务状态为停止，并清空下次执行时间
            task.setStatus("stopped");
            task.setEnabled(false);
            task.setNextExecuteTime(null); // 清空下次执行时间
            queryTaskService.updateById(task);
            
            result.put("success", true);
            result.put("message", "任务停止成功");
        } catch (Exception e) {
            log.error("停止任务失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 验证任务配置并测试SQL（会连接数据库）
     */
    @PostMapping("/validate")
    public Map<String, Object> validateTask(@RequestBody QueryTask task) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 验证任务对象不为空
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务对象不能为空");
                return result;
            }
            
            Map<String, Object> validateResult = queryTaskService.validateTaskWithSql(task);
            result.put("success", true);
            result.put("data", validateResult);
        } catch (Exception e) {
            log.error("验证任务配置失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 测试发送 - 验证任务配置并发送钉钉消息（复用executeTask核心逻辑）
     */
    @PostMapping("/test-send")
    public Map<String, Object> testSend(@RequestBody QueryTask task) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 验证任务对象不为空
            if (task == null) {
                result.put("success", false);
                result.put("message", "任务对象不能为空");
                return result;
            }
            
            // 先验证任务配置
            Map<String, Object> validateResult = queryTaskService.validateTaskWithSql(task);
            if (!(Boolean) validateResult.get("valid")) {
                result.put("success", false);
                result.put("message", "任务配置验证失败：" + validateResult.get("message"));
                return result;
            }
            
            // 使用重构后的testSendDingTalk方法，复用executeTask的核心逻辑
            boolean sendResult = queryTaskService.testSendDingTalk(task);
            if (sendResult) {
                result.put("success", true);
                result.put("message", "测试发送成功，请检查钉钉群消息。测试使用了与正式执行相同的业务逻辑。");
            } else {
                result.put("success", false);
                result.put("message", "测试发送失败");
            }
        } catch (Exception e) {
            log.error("测试发送失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 获取Cron表达式示例
     */
    @GetMapping("/cron-examples")
    public Map<String, Object> getCronExamples() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<Map<String, String>> examples = java.util.Arrays.asList(
            createMap("expression", "0 */5 * * * ?", "description", "每5分钟执行一次"),
            createMap("expression", "0 0 */1 * * ?", "description", "每小时执行一次"),
            createMap("expression", "0 0 9 * * ?", "description", "每天上午9点执行"),
            createMap("expression", "0 0 9 * * MON-FRI", "description", "工作日上午9点执行"),
            createMap("expression", "0 0 0 1 * ?", "description", "每月1号凌晨执行")
        );
            result.put("success", true);
            result.put("data", examples);
        } catch (Exception e) {
            log.error("获取Cron表达式示例失败", e);
            result.put("success", false);
            result.put("message", e.getMessage());
        }
        return result;
    }

    /**
     * 创建Map的辅助方法
     */
    private Map<String, String> createMap(String key1, String value1, String key2, String value2) {
        Map<String, String> map = new HashMap<>();
        map.put(key1, value1);
        map.put(key2, value2);
        return map;
    }

    /**
     * SQL性能分析
     */
    @PostMapping("/analyze-performance")
    public Map<String, Object> analyzeSqlPerformance(@RequestBody SqlPerformanceRequestDTO request) {
        Map<String, Object> result = new HashMap<>();
        try {
            String sql = request.getSqlQuery();
            Long databaseConfigId = request.getDatabaseConfigId();
            
            if (sql == null || sql.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "SQL语句不能为空");
                return result;
            }
            
            if (databaseConfigId == null) {
                result.put("success", false);
                result.put("message", "数据库配置ID不能为空");
                return result;
            }
            
            // 获取数据库配置
            DatabaseConfig dbConfig = databaseConfigService.getById(databaseConfigId);
            if (dbConfig == null || !dbConfig.getEnabled()) {
                result.put("success", false);
                result.put("message", "数据库配置不存在或已禁用");
                return result;
            }
            
            // 执行性能分析
            SqlPerformanceAnalysisDTO analysisResult = databaseService.analyzeSqlPerformance(sql, databaseConfigId);
            result.put("success", true);
            result.put("data", analysisResult);
            
        } catch (Exception e) {
            log.error("SQL性能分析失败", e);
            result.put("success", false);
            result.put("message", "性能分析失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 导入任务配置
     */
    @PostMapping("/import")
    public Map<String, Object> importTasks(@RequestParam("file") MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            if (file.isEmpty()) {
                result.put("success", false);
                result.put("message", "请选择要导入的文件");
                return result;
            }
            
            String fileName = file.getOriginalFilename();
            List<Map<String, Object>> taskMaps;
            
            if (fileName != null && (fileName.endsWith(".xlsx") || fileName.endsWith(".xls"))) {
                // 解析Excel文件
                taskMaps = parseExcelFile(file);
            } else {
                // 解析JSON文件
                taskMaps = parseJsonFile(file);
            }
            
            if (taskMaps == null || taskMaps.isEmpty()) {
                result.put("success", false);
                result.put("message", "导入文件中没有找到任务配置");
                return result;
            }
            
            int importCount = 0;
            int skipCount = 0;
            List<String> errors = new ArrayList<>();
            
            ObjectMapper objectMapper = new ObjectMapper();
            objectMapper.registerModule(new JavaTimeModule());
            objectMapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
            
            for (Map<String, Object> taskMap : taskMaps) {
                try {
                    // 转换为QueryTask对象
                    QueryTask task = objectMapper.convertValue(taskMap, QueryTask.class);
                    
                    // 重置ID和时间字段
                    task.setId(null);
                    task.setCreateTime(null);
                    task.setUpdateTime(null);
                    task.setLastExecuteTime(null);
                    task.setNextExecuteTime(null);
                    task.setExecuteCount(0);
                    task.setSuccessCount(0);
                    task.setFailureCount(0);
                    task.setEnabled(false); // 导入的任务默认为停止状态
                    task.setStatus("STOPPED");
                    
                    // 验证必填字段
                    if (task.getTaskName() == null || task.getTaskName().trim().isEmpty()) {
                        errors.add("任务名称不能为空，已跳过");
                        skipCount++;
                        continue;
                    }
                    
                    if (task.getSqlContent() == null || task.getSqlContent().trim().isEmpty()) {
                        errors.add("任务 '" + task.getTaskName() + "' 的SQL语句不能为空，已跳过");
                        skipCount++;
                        continue;
                    }
                    
                    // 验证数据库配置是否存在（如果提供了ID）
                    if (task.getDatabaseConfigId() != null) {
                        DatabaseConfig dbConfig = databaseConfigService.getById(task.getDatabaseConfigId());
                        if (dbConfig == null) {
                            errors.add("任务 '" + task.getTaskName() + "' 引用的数据库配置不存在，已跳过");
                            skipCount++;
                            continue;
                        }
                    }
                    
                    // 验证告警模板是否存在（如果提供了ID）
                    if (task.getAlertTemplateId() != null) {
                        AlertTemplate template = alertTemplateService.getById(task.getAlertTemplateId());
                        if (template == null) {
                            errors.add("任务 '" + task.getTaskName() + "' 引用的告警模板不存在，已跳过");
                            skipCount++;
                            continue;
                        }
                    }
                    
                    // 保存任务
                    queryTaskService.save(task);
                    importCount++;
                    log.info("成功导入任务: {}, ID: {}", task.getTaskName(), task.getId());
                    
                } catch (Exception e) {
                    log.error("导入任务失败:{}", e.getMessage());
                    errors.add("导入任务失败: " + e.getMessage());
                    skipCount++;
                }
            }
            
            result.put("success", true);
            result.put("importCount", importCount);
            result.put("skipCount", skipCount);
            result.put("totalCount", taskMaps.size());
            
            if (!errors.isEmpty()) {
                result.put("errors", errors);
            }
            
            String message = String.format("导入完成！成功导入 %d 个任务，跳过 %d 个任务", importCount, skipCount);
            result.put("message", message);
            
        } catch (Exception e) {
            log.error("导入任务配置失败", e);
            result.put("success", false);
            result.put("message", "导入失败: " + e.getMessage());
        }
        
        return result;
    }
    
    /**
     * 解析JSON文件
     */
    private List<Map<String, Object>> parseJsonFile(MultipartFile file) throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        
        Map<String, Object> importData = objectMapper.readValue(file.getInputStream(), Map.class);
        
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> taskMaps = (List<Map<String, Object>>) importData.get("tasks");
        
        return taskMaps;
    }
    
    /**
     * 解析Excel文件
     */
    private List<Map<String, Object>> parseExcelFile(MultipartFile file) throws Exception {
        List<Map<String, Object>> taskMaps = new ArrayList<>();
        
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            
            // 获取标题行
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new Exception("Excel文件格式错误：缺少标题行");
            }
            
            // 解析标题行，建立列索引映射
            Map<String, Integer> columnMap = new HashMap<>();
            for (Cell cell : headerRow) {
                String header = getCellStringValue(cell);
                if (!header.trim().isEmpty()) {
                    columnMap.put(header, cell.getColumnIndex());
                }
            }
            
            log.info("Excel文件列映射: {}", columnMap.keySet());
            
            // 验证必要的列是否存在
            if (!columnMap.containsKey("任务名称") || !columnMap.containsKey("SQL语句")) {
                throw new Exception("Excel文件格式错误：缺少必要的列（任务名称、SQL语句）");
            }
            
            // 解析数据行
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                // 检查是否为空行（任务名称和SQL语句都为空）
                String taskName = getCellStringValue(row.getCell(columnMap.get("任务名称")));
                String sqlContent = getCellStringValue(row.getCell(columnMap.get("SQL语句")));
                
                if (taskName.trim().isEmpty() && sqlContent.trim().isEmpty()) {
                    log.debug("跳过空行: {}", i);
                    continue;
                }
                
                Map<String, Object> taskMap = new HashMap<>();
                
                // 解析基本字段
                taskMap.put("taskName", taskName);
                taskMap.put("sqlContent", sqlContent);
                
                // 解析数据库配置
                if (columnMap.containsKey("数据库配置ID")) {
                    String dbConfigId = getCellStringValue(row.getCell(columnMap.get("数据库配置ID")));
                    if (!dbConfigId.trim().isEmpty()) {
                        try {
                            taskMap.put("databaseConfigId", Long.parseLong(dbConfigId.trim()));
                        } catch (NumberFormatException e) {
                            log.warn("数据库配置ID格式错误，行: {}, 值: {}", i, dbConfigId);
                        }
                    }
                }
                
                // 解析告警模板
                if (columnMap.containsKey("告警模板ID")) {
                    String alertTemplateId = getCellStringValue(row.getCell(columnMap.get("告警模板ID")));
                    if (!alertTemplateId.trim().isEmpty()) {
                        try {
                            taskMap.put("alertTemplateId", Long.parseLong(alertTemplateId.trim()));
                        } catch (NumberFormatException e) {
                            log.warn("告警模板ID格式错误，行: {}, 值: {}", i, alertTemplateId);
                        }
                    }
                }
                
                // 解析调度配置
                if (columnMap.containsKey("Cron表达式")) {
                    String cronExpression = getCellStringValue(row.getCell(columnMap.get("Cron表达式")));
                    if (!cronExpression.trim().isEmpty()) {
                        taskMap.put("cronExpression", cronExpression.trim());
                    }
                }
                
                // 解析告警配置
                if (columnMap.containsKey("告警条件")) {
                    String alertCondition = getCellStringValue(row.getCell(columnMap.get("告警条件")));
                    if (!alertCondition.trim().isEmpty()) {
                        taskMap.put("alertCondition", alertCondition.trim());
                    }
                }
                if (columnMap.containsKey("阈值")) {
                    String threshold = getCellStringValue(row.getCell(columnMap.get("阈值")));
                    if (!threshold.trim().isEmpty()) {
                        try {
                            taskMap.put("threshold", Integer.parseInt(threshold.trim()));
                        } catch (NumberFormatException e) {
                            log.warn("阈值格式错误，行: {}, 值: {}", i, threshold);
                        }
                    }
                }
                if (columnMap.containsKey("结果模式")) {
                    String resultMode = getCellStringValue(row.getCell(columnMap.get("结果模式")));
                    if (!resultMode.trim().isEmpty()) {
                        taskMap.put("resultMode", resultMode.trim());
                    }
                }
                if (columnMap.containsKey("目标字段")) {
                    String targetField = getCellStringValue(row.getCell(columnMap.get("目标字段")));
                    if (!targetField.trim().isEmpty()) {
                        taskMap.put("targetField", targetField.trim());
                    }
                }
                if (columnMap.containsKey("结果格式")) {
                    String resultFormat = getCellStringValue(row.getCell(columnMap.get("结果格式")));
                    if (!resultFormat.trim().isEmpty()) {
                        taskMap.put("resultFormat", resultFormat.trim());
                    }
                }
                if (columnMap.containsKey("阈值模式")) {
                    String thresholdMode = getCellStringValue(row.getCell(columnMap.get("阈值模式")));
                    if (!thresholdMode.trim().isEmpty()) {
                        taskMap.put("thresholdMode", thresholdMode.trim());
                    }
                }
                if (columnMap.containsKey("阈值字段")) {
                    String thresholdField = getCellStringValue(row.getCell(columnMap.get("阈值字段")));
                    if (!thresholdField.trim().isEmpty()) {
                        taskMap.put("thresholdField", thresholdField.trim());
                    }
                }
                
                // 解析钉钉配置
                if (columnMap.containsKey("钉钉配置ID")) {
                    String dingtalkConfigId = getCellStringValue(row.getCell(columnMap.get("钉钉配置ID")));
                    if (!dingtalkConfigId.trim().isEmpty()) {
                        try {
                            taskMap.put("dingtalkConfigId", Long.parseLong(dingtalkConfigId.trim()));
                        } catch (NumberFormatException e) {
                            log.warn("钉钉配置ID格式错误，行: {}, 值: {}", i, dingtalkConfigId);
                        }
                    }
                }
                if (columnMap.containsKey("@所有人")) {
                    String atAll = getCellStringValue(row.getCell(columnMap.get("@所有人")));
                    taskMap.put("atAll", "是".equals(atAll.trim()));
                }
                if (columnMap.containsKey("@手机号")) {
                    String atMobiles = getCellStringValue(row.getCell(columnMap.get("@手机号")));
                    if (!atMobiles.trim().isEmpty()) {
                        taskMap.put("atMobiles", atMobiles.trim());
                    }
                }
                if (columnMap.containsKey("钉钉模式")) {
                    String dingtalkMode = getCellStringValue(row.getCell(columnMap.get("钉钉模式")));
                    if (!dingtalkMode.trim().isEmpty()) {
                        taskMap.put("dingtalkMode", dingtalkMode.trim());
                    }
                }
                if (columnMap.containsKey("模板模式")) {
                    String templateMode = getCellStringValue(row.getCell(columnMap.get("模板模式")));
                    if (!templateMode.trim().isEmpty()) {
                        taskMap.put("templateMode", templateMode.trim());
                    }
                }
                
                // 解析备注
                if (columnMap.containsKey("备注")) {
                    String remark = getCellStringValue(row.getCell(columnMap.get("备注")));
                    if (!remark.trim().isEmpty()) {
                        taskMap.put("remark", remark.trim());
                    }
                }
                
                // 设置默认值
                taskMap.put("enabled", false);
                taskMap.put("status", "STOPPED");
                
                log.debug("解析任务数据，行: {}, 任务名称: {}", i, taskName);
                taskMaps.add(taskMap);
            }
        }
        
        log.info("Excel解析完成，共解析到 {} 个任务", taskMaps.size());
        return taskMaps;
    }
    
    /**
     * 获取单元格字符串值
     */
    private String getCellStringValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                return String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return "";
        }
    }
}