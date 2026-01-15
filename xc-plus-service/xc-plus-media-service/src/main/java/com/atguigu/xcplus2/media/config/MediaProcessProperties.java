package com.atguigu.xcplus2.media.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 媒体处理配置属性类
 * 
 * 配置说明：
 * - 所有配置项都有合理的默认值，可根据实际环境调整
 * - 支持Spring Boot的配置热更新
 * - 配置项说明请参考各字段的详细注释
 * 
 * 配置示例：
 * media:
 *   process:
 *     video:
 *       ffmpeg-path: D:/ffmpeg/bin/ffmpeg.exe
 *       ffprobe-path: D:/ffmpeg/bin/ffprobe.exe
 *       max-concurrent-tasks: 3
 *       max-retries: 3
 */
@Data
@Component
@ConfigurationProperties(prefix = "media.process")
public class MediaProcessProperties {

    /**
     * 视频处理配置
     */
    private VideoConfig video = new VideoConfig();

    @Data
    public static class VideoConfig {
        
        /**
         * 最大并发处理任务数
         * 
         * 说明：
         * - 单个执行器同时处理的最大任务数
         * - 默认值：CPU核心数的一半
         * - 可根据服务器内存和CPU性能调整
         * - 建议值：CPU核心数/2，但不超过8
         */
        private int maxConcurrentTasks = Runtime.getRuntime().availableProcessors() / 2;
        
        /**
         * 任务超时时间（分钟）
         * 
         * 说明：
         * - 单个任务的最大处理时间
         * - 超时后任务将被标记为失败
         * - 转码通常比重封装耗时更长
         * - 建议值：30分钟
         * - 默认值：30
         */
        private long taskTimeoutMinutes = 30;
        
        /**
         * 重试次数
         * 
         * 说明：
         * - 任务失败后的最大重试次数
         * - 超过此次数后任务状态将标记为最终失败
         * - 建议值：3-5次
         * - 默认值：3
         */
        private int maxRetries = 3;
        
        /**
         * FFmpeg可执行文件路径
         * 
         * 说明：
         * - 必须配置，否则系统无法启动
         * - 支持Windows和Linux路径格式
         * - 建议使用绝对路径
         * - 确保文件存在且有执行权限
         * 
         * 示例：
         * - Windows: D:/ffmpeg/bin/ffmpeg.exe
         * - Linux: /usr/local/bin/ffmpeg
         */
        private String ffmpegPath = "ffmpeg";
        
        /**
         * FFprobe可执行文件路径
         * 
         * 说明：
         * - 用于视频文件分析
         * - 支持Windows和Linux路径格式
         * - 建议使用绝对路径
         * - 确保文件存在且有执行权限
         * 
         * 示例：
         * - Windows: D:/ffmpeg/bin/ffprobe.exe
         * - Linux: /usr/local/bin/ffprobe
         */
        private String ffprobePath = "ffprobe";
        
        /**
         * 输出目录
         * 
         * 说明：
         * - 处理后视频文件的存储目录
         * - 确保目录存在且有写权限
         * - 建议使用相对路径或配置的媒体目录
         * - 默认值：/data/media/output
         */
        private String outputDir = "/data/media/output";
        
        /**
         * 临时文件目录
         * 
         * 说明：
         * - 视频处理过程中临时文件的存储目录
         * - 确保目录存在且有写权限
         * - 系统会自动清理临时文件
         * - 默认值：/data/media/temp
         */
        private String tempDir = "/data/media/temp";
        
        /**
         * 是否启用流式处理
         * 
         * 说明：
         * - true：使用MinIO预签名URL进行流式处理（推荐）
         * - false：下载文件到本地后处理
         * - 流式处理可以节省磁盘空间，但网络要求较高
         * - 默认值：true
         */
        private boolean enableStreamProcessing = true;
        
        /**
         * 初始重试延迟时间（毫秒）
         * 
         * 说明：
         * - 第一次重试的等待时间
         * - 后续重试时间会按倍数递增
         * - 建议值：1000ms（1秒）
         * - 默认值：1000
         */
        private long initialRetryDelayMs = 1000;
        
        /**
         * 最大重试延迟时间（毫秒）
         * 
         * 说明：
         * - 重试延迟时间的上限
         * - 避免重试间隔过长
         * - 建议值：15000ms（15秒）
         * - 默认值：15000
         */
        private long maxRetryDelayMs = 15000;
        
        /**
         * 重试延迟倍数
         * 
         * 说明：
         * - 每次重试延迟时间的递增倍数
         * - 实现指数退避算法：delay = min(initialDelay * multiplier^retryCount, maxDelay)
         * - 建议值：2.0（指数退避）
         * - 默认值：2.0
         */
        private double retryDelayMultiplier = 2.0;
    }
}