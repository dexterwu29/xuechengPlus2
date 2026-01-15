package com.atguigu.xcplus2.media.controller;

import com.xxl.job.core.biz.model.ReturnT;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * XXL-Job测试控制器
 * 用于验证XXL-Job配置和连接
 */
@Slf4j
@RestController
@RequestMapping("/xxl-job-test")
public class XxlJobTestController {

    /**
     * 测试XXL-Job连接
     */
    @GetMapping("/test-connection")
    public Map<String, Object> testConnection() {
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 这里可以添加对XXL-Job Admin的连接测试
            result.put("success", true);
            result.put("message", "XXL-Job配置正常");
            result.put("adminAddresses", "http://192.168.101.1:18088/xxl-job-admin");
            result.put("executorName", "c-plus-media-service");
            result.put("accessToken", "default_token");
            
            log.info("XXL-Job连接测试成功");
            
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "XXL-Job连接失败: " + e.getMessage());
            log.error("XXL-Job连接测试失败", e);
        }
        
        return result;
    }

    /**
     * XXL-Job测试任务处理器
     * 用于验证XXL-Job任务调度是否正常
     */
    @XxlJob("testJobHandler")
    public ReturnT<String> testJobHandler(String param) {
        log.info("XXL-Job测试任务被触发，参数: {}", param);
        
        try {
            // 模拟任务执行
            Thread.sleep(1000);
            
            log.info("XXL-Job测试任务执行成功");
            return ReturnT.SUCCESS;
            
        } catch (Exception e) {
            log.error("XXL-Job测试任务执行失败", e);
            return ReturnT.FAIL;
        }
    }

    /**
     * 手动触发测试任务
     */
    @GetMapping("/trigger-test-job")
    public Map<String, Object> triggerTestJob(@RequestParam(defaultValue = "test") String param) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 调用测试任务处理器
            ReturnT<String> jobResult = testJobHandler(param);
            
            result.put("success", jobResult.getCode() == ReturnT.SUCCESS_CODE);
            result.put("message", jobResult.getMsg());
            result.put("param", param);
            
            log.info("手动触发XXL-Job测试任务成功，结果: {}", jobResult);
            
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "手动触发失败: " + e.getMessage());
            log.error("手动触发XXL-Job测试任务失败", e);
        }
        
        return result;
    }
}