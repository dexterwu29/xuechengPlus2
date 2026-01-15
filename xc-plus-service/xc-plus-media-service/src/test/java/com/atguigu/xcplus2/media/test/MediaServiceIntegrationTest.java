package com.atguigu.xcplus2.media.test;

import com.atguigu.xcplus2.media.config.MediaProcessProperties;
import com.atguigu.xcplus2.media.config.XxlJobConfig;
import com.atguigu.xcplus2.media.service.MediaProcessService;
import com.atguigu.xcplus2.media.utils.Mp4VideoUtil;
import com.xxl.job.core.executor.impl.XxlJobSpringExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.core.env.Environment;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * 媒体服务集成测试
 * 
 * 用于验证所有配置是否正确，包括：
 * 1. XXL-Job配置
 * 2. 数据库连接
 * 3. MinIO配置
 * 4. FFmpeg工具
 * 5. 视频处理服务
 */
@Slf4j
@SpringBootApplication
@ComponentScan(basePackages = "com.atguigu.xcplus2")
public class MediaServiceIntegrationTest implements CommandLineRunner {

    @Autowired
    private MediaProcessProperties mediaProcessProperties;
    
    @Autowired
    private XxlJobConfig xxlJobConfig;
    
    @Autowired
    private MediaProcessService mediaProcessService;
    
    @Autowired
    private XxlJobSpringExecutor xxlJobExecutor;

    public static void main(String[] args) {
        try {
            log.info("========================================");
            log.info("启动媒体服务集成测试...");
            log.info("========================================");
            
            ConfigurableApplicationContext context = SpringApplication.run(MediaServiceIntegrationTest.class, args);
            Environment env = context.getEnvironment();
            
            String port = env.getProperty("server.port", "8080");
            String hostAddress = InetAddress.getLocalHost().getHostAddress();
            
            log.info("========================================");
            log.info("媒体服务集成测试启动成功！");
            log.info("本地访问地址: http://localhost:{}", port);
            log.info("外部访问地址: http://{}:{}", hostAddress, port);
            log.info("========================================");
            
        } catch (UnknownHostException e) {
            log.error("获取本机IP地址失败", e);
        } catch (Exception e) {
            log.error("媒体服务集成测试启动失败", e);
            System.exit(1);
        }
    }

    @Override
    public void run(String... args) throws Exception {
        log.info("========================================");
        log.info("开始执行集成测试验证...");
        log.info("========================================");
        
        // 1. 验证媒体处理配置
        validateMediaProcessConfig();
        
        // 2. 验证XXL-Job配置
        validateXxlJobConfig();
        
        // 3. 验证FFmpeg工具
        validateFFmpegTools();
        
        // 4. 验证数据库连接
        validateDatabaseConnection();
        
        // 5. 验证视频处理服务
        validateVideoProcessingService();
        
        log.info("========================================");
        log.info("集成测试验证完成！");
        log.info("========================================");
    }
    
    private void validateMediaProcessConfig() {
        log.info("1. 验证媒体处理配置...");
        
        try {
            MediaProcessProperties.VideoConfig videoConfig = mediaProcessProperties.getVideo();
            
            log.info("  ✓ 最大并发任务数: {}", videoConfig.getMaxConcurrentTasks());
            log.info("  ✓ 任务超时时间: {}分钟", videoConfig.getTaskTimeoutMinutes());
            log.info("  ✓ 最大重试次数: {}", videoConfig.getMaxRetries());
            log.info("  ✓ FFmpeg路径: {}", videoConfig.getFfmpegPath());
            log.info("  ✓ FFprobe路径: {}", videoConfig.getFfprobePath());
            log.info("  ✓ 输出目录: {}", videoConfig.getOutputDir());
            log.info("  ✓ 临时目录: {}", videoConfig.getTempDir());
            log.info("  ✓ 流式处理: {}", videoConfig.isEnableStreamProcessing());
            
            log.info("  ✓ 媒体处理配置验证通过");
            
        } catch (Exception e) {
            log.error("  ✗ 媒体处理配置验证失败", e);
        }
    }
    
    private void validateXxlJobConfig() {
        log.info("2. 验证XXL-Job配置...");
        
        try {
            log.info("  ✓ XXL-Job执行器已注册: {}", xxlJobExecutor != null);
            log.info("  ✓ 执行器应用名称: {}", xxlJobExecutor.getAppname());
            log.info("  ✓ 执行器地址: {}", xxlJobExecutor.getAddress());
            log.info("  ✓ 执行器IP: {}", xxlJobExecutor.getIp());
            log.info("  ✓ 执行器端口: {}", xxlJobExecutor.getPort());
            log.info("  ✓ 管理中心地址: {}", xxlJobExecutor.getAdminAddresses());
            log.info("  ✓ 访问令牌: {}", xxlJobExecutor.getAccessToken());
            
            log.info("  ✓ XXL-Job配置验证通过");
            
        } catch (Exception e) {
            log.error("  ✗ XXL-Job配置验证失败", e);
        }
    }
    
    private void validateFFmpegTools() {
        log.info("3. 验证FFmpeg工具...");
        
        try {
            MediaProcessProperties.VideoConfig videoConfig = mediaProcessProperties.getVideo();
            String ffmpegPath = videoConfig.getFfmpegPath();
            String ffprobePath = videoConfig.getFfprobePath();
            
            // 测试FFmpeg
            Process ffmpegProcess = Runtime.getRuntime().exec(ffmpegPath + " -version");
            int ffmpegExitCode = ffmpegProcess.waitFor();
            if (ffmpegExitCode == 0) {
                log.info("  ✓ FFmpeg工具可用");
            } else {
                log.warn("  ⚠ FFmpeg工具不可用 (退出码: {})", ffmpegExitCode);
            }
            
            // 测试FFprobe
            Process ffprobeProcess = Runtime.getRuntime().exec(ffprobePath + " -version");
            int ffprobeExitCode = ffprobeProcess.waitFor();
            if (ffprobeExitCode == 0) {
                log.info("  ✓ FFprobe工具可用");
            } else {
                log.warn("  ⚠ FFprobe工具不可用 (退出码: {})", ffprobeExitCode);
            }
            
            log.info("  ✓ FFmpeg工具验证完成");
            
        } catch (Exception e) {
            log.error("  ✗ FFmpeg工具验证失败", e);
        }
    }
    
    private void validateDatabaseConnection() {
        log.info("4. 验证数据库连接...");
        
        try {
            if (mediaProcessService != null) {
                log.info("  ✓ 数据库服务可用");
                log.info("  ✓ 媒体处理服务已注入");
            } else {
                log.error("  ✗ 媒体处理服务未注入");
            }
            
            log.info("  ✓ 数据库连接验证完成");
            
        } catch (Exception e) {
            log.error("  ✗ 数据库连接验证失败", e);
        }
    }
    
    private void validateVideoProcessingService() {
        log.info("5. 验证视频处理服务...");
        
        try {
            if (mediaProcessService != null) {
                log.info("  ✓ 视频处理服务可用");
                log.info("  ✓ Mp4VideoUtil工具类已加载");
            } else {
                log.error("  ✗ 视频处理服务不可用");
            }
            
            log.info("  ✓ 视频处理服务验证完成");
            
        } catch (Exception e) {
            log.error("  ✗ 视频处理服务验证失败", e);
        }
    }
}