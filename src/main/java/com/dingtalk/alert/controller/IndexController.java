package com.dingtalk.alert.controller;

import com.dingtalk.alert.entity.AiConfig;
import com.dingtalk.alert.service.AiConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 主页控制器
 * 
 * @author system
 * @since 2024-01-01
 */
@Controller
public class IndexController {

    @Autowired
    private AiConfigService aiConfigService;

    /**
     * 首页
     */
    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("title", "钉钉告警系统");
        return "index";
    }

    /**
     * 数据库配置页面
     */
    @GetMapping("/database")
    public String database(Model model) {
        model.addAttribute("title", "数据库配置");
        return "database";
    }

    /**
     * 告警模板页面
     */
    @GetMapping("/template")
    public String template(Model model) {
        model.addAttribute("title", "告警模板");
        return "template";
    }

    /**
     * 查询任务页面
     */
    @GetMapping("/task")
    public String task(Model model) {
        model.addAttribute("title", "查询任务");
        return "task";
    }

    /**
     * 执行记录页面
     */
    @GetMapping("/record")
    public String record(Model model) {
        model.addAttribute("title", "执行记录");
        return "record";
    }

    /**
     * 钉钉配置页面
     */
    @GetMapping("/dingtalk")
    public String dingtalk(Model model) {
        model.addAttribute("title", "钉钉配置");
        return "dingtalk";
    }

}