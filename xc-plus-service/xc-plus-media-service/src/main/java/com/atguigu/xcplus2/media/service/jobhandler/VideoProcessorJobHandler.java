package com.atguigu.xcplus2.media.service.jobhandler;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.common.utilsByHM.Mp4VideoUtil;
import com.atguigu.xcplus2.media.config.VideoProcessProperties;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.media.service.MediaProcessService;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.entity.media.MediaProcess;
import com.atguigu.xcplus2.model.enums.MediaProcessStatus;
import com.atguigu.xcplus2.model.enums.MediaProcessTaskType;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import io.minio.*;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 视频处理任务执行器
 * <p>
 * 功能说明：
 * - 处理MediaProcess表中的待处理视频任务
 * - 支持重封装和转码两种处理模式
 * - 实现分布式分片处理，支持多实例部署
 * - 自动更新任务状态和迁移历史记录
 * - 集成MinIO存储和FFmpeg处理
 *
 * @author system
 * @date 2026-01-15
 */
@Slf4j
@Component
public class VideoProcessorJobHandler {

    @Resource
    private MediaProcessService mediaProcessService;

    @Resource
    private MediaFilesService mediaFilesService;

    @Resource
    private MinioClient minioClient;

    @Resource
    private VideoProcessProperties videoProcessProperties;

    private String ffmpegPath;
    private int batchSize;
    private int maxRetries;

    /**
     * XXL-Job视频处理任务执行器
     *
     * @XxlJob注解说明： 1. 这是XXL-Job框架的核心注解，不是Spring注解
     * 2. 作用：将方法注册为分布式任务执行器
     * 3. "videoProcessorJobHandler"是任务标识符，在XXL-Job管理中心配置
     * 4. 框架会自动扫描所有带@XxlJob注解的方法并注册
     * 5. 调用机制：XXL-Job调度中心通过HTTP调用执行器，反射执行此方法
     * 6. 0 usage不是注入bean，而是表示这个方法被框架管理，不需要手动调用
     * <p>
     * 执行流程：
     * 1. XXL-Job调度中心触发任务
     * 2. 调度中心HTTP调用执行器服务
     * 3. 执行器通过反射找到@XxlJob("videoProcessorJobHandler")方法
     * 4. 执行该方法并返回结果
     * 5. 调度中心记录执行日志和状态
     * <p>
     * 处理流程：
     * 1. 初始化配置参数
     * 2. 获取分片信息（支持分布式部署）
     * 3. 批量抢占待处理任务
     * 4. 分片任务过滤
     * 5. 逐个处理任务
     * 6. 异常处理和状态更新
     */
    @XxlJob("videoProcessorJobHandler")
    public void handle() throws Exception {
        // 步骤1: 初始化配置参数
        initializeProperties();

        // 步骤2: 获取XXL-Job分片信息
        int shardIndex = XxlJobHelper.getShardIndex();
        int shardTotal = XxlJobHelper.getShardTotal();

        log.info("🚀 开始视频处理任务，shardIndex={}/{}, batchSize={}", shardIndex, shardTotal, batchSize);

        try {
            // 步骤3: 批量抢占待处理任务
            List<MediaProcess> tasks = mediaProcessService.claimPendingTasks(batchSize, "videoProcessorJobHandler-" + shardIndex);

            log.info("📊 任务抢占结果，预期批量大小={}, 实际抢占到={}, shardIndex={}",
                    batchSize, tasks.size(), shardIndex);

            // 步骤4: 分片任务过滤和逐个处理
            int processedCount = 0;
            for (MediaProcess task : tasks) {
                if (!shouldPickTask(task.getId(), shardIndex, shardTotal)) {
                    log.debug("🔄 任务不属于当前分片，跳过处理，taskId={}, shardIndex={}", task.getId(), shardIndex);
                    continue;
                }

                try {
                    processSingleTask(task);
                    processedCount++;
                } catch (Exception e) {
                    handleTaskFailure(task, e);
                }
            }

            log.info("✅ 视频处理任务完成，分片={}/{}, 总任务={}, 成功处理={}",
                    shardIndex, shardTotal, tasks.size(), processedCount);

        } catch (Exception e) {
            log.error("❌ 视频处理任务执行异常，shardIndex={}, err={}", shardIndex, e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 初始化配置参数
     * <p>
     * 加载步骤：
     * 1. FFmpeg可执行文件路径
     * 2. 批处理任务大小
     * 3. 最大重试次数
     * 4. 参数有效性校验
     */
    private void initializeProperties() {
        try {
            // 步骤1: 加载FFmpeg路径
            this.ffmpegPath = videoProcessProperties.getFfmpegpath();
            if (StrUtil.isBlank(ffmpegPath)) {
                log.error("❌ FFmpeg路径未配置，请检查videoprocess.ffmpegpath配置");
                throw new IllegalStateException("FFmpeg路径未配置，请检查videoprocess.ffmpegpath配置");
            }

            // 步骤2: 加载批处理参数
            this.batchSize = videoProcessProperties.getBatchsize();
            if (batchSize <= 0) {
                log.warn("⚠️ 批处理大小配置无效，使用默认值20，config={}", batchSize);
                this.batchSize = 20;
            }

            // 步骤3: 加载重试参数
            this.maxRetries = videoProcessProperties.getMaxretries();
            if (maxRetries < 0) {
                log.warn("⚠️ 最大重试次数配置无效，使用默认值3，config={}", maxRetries);
                this.maxRetries = 3;
            }

            log.info("📝 配置参数初始化完成，ffmpegPath={}, batchSize={}, maxRetries={}",
                    ffmpegPath, batchSize, maxRetries);

        } catch (Exception e) {
            log.error("❌ 配置参数初始化失败，err={}", e.getMessage(), e);
            throw new IllegalStateException("配置参数初始化失败: " + e.getMessage());
        }
    }

    /**
     * 分片任务过滤方法
     * <p>
     * 算法说明：
     * - 使用任务ID的哈希值进行分片分配
     * - 确保相同任务总是分配到相同分片
     * - 支持动态扩缩容，任务分布相对均匀
     *
     * @param taskId     任务ID
     * @param shardIndex 当前分片索引
     * @param shardTotal 总分片数
     * @return true-属于当前分片，false-不属于当前分片
     */
    private boolean shouldPickTask(Long taskId, int shardIndex, int shardTotal) {
        // 单分片模式：处理所有任务
        if (shardTotal <= 1) {
            return true;
        }

        // 多分片模式：基于哈希值分配
        long hash = Math.abs(taskId != null ? taskId : 0L);
        boolean belongsToCurrentShard = (hash % shardTotal) == shardIndex;

        log.debug("分片任务过滤，taskId={}, hash={}, shardIndex={}/{}, belongs={}",
                taskId, hash, shardIndex, shardTotal, belongsToCurrentShard);

        return belongsToCurrentShard;
    }

    /**
     * 处理单个视频任务
     * <p>
     * 处理流程：
     * 1. 解析任务参数，构建源文件和目标文件路径
     * 2. 获取MinIO预签名URL，用于流式处理
     * 3. 创建临时文件，用于本地处理
     * 4. 根据任务类型选择处理策略（remux优先）
     * 5. 执行视频处理（remux或transcode）
     * 6. 上传处理后的文件到MinIO
     * 7. 校验上传结果
     * 8. 更新任务状态为成功
     * 9. 迁移任务至历史记录
     * 10. 更新MediaFiles表
     * 11. 清理临时文件
     *
     * @param task 媒体处理任务
     * @throws Exception 处理过程中的任何异常
     */
    private void processSingleTask(MediaProcess task) throws Exception {
        // 步骤1: 解析任务参数
        String srcBucket = task.getBucket();
        String srcPath = task.getFilePath();
        String fileId = task.getFileId();

        // 构建目标文件路径：使用MD5前两级作为目录结构，确保文件分布均匀
        String prefix = fileId.charAt(0) + "/" + fileId.charAt(1) + "/";
        String dstBucket = srcBucket;  // 目标桶与源桶相同
        String dstPath = prefix + fileId + ".mp4";  // 统一输出为MP4格式

        log.info("🎬 开始处理视频任务，fileId={}, src={}/{}, dst={}/{}",
                fileId, srcBucket, srcPath, dstBucket, dstPath);

        try {
            // 步骤2: 获取源文件的MinIO预签名URL
            String srcUrl = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder().method(Method.GET).bucket(srcBucket).object(srcPath).build()
            );
            log.debug("获取源文件预签名URL成功，fileId={}", fileId);

            // 步骤3: 创建临时文件
            File tempDir = new File(videoProcessProperties.getTempDir());
            if (!tempDir.exists()) {
                boolean created = tempDir.mkdirs();
                log.debug("创建临时目录，path={}, created={}", tempDir.getAbsolutePath(), created);
            }
            File tmpOut = Files.createTempFile(tempDir.toPath(), "video_process_", ".mp4").toFile();
            log.debug("创建临时文件成功，fileId={}, tempFile={}", fileId, tmpOut.getAbsolutePath());

            try {
                // 步骤4: 执行视频处理
                Mp4VideoUtil.VideoProcessResult result = executeVideoProcessing(task, srcUrl, tmpOut.getAbsolutePath());

                if (!result.isOk()) {
                    String errorMsg = "视频处理失败: " + result.getErrMsg();
                    log.error("❌ {}", errorMsg);
                    throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, errorMsg);
                }

                log.info("✅ 视频处理成功，fileId={}, outputSize={}bytes, duration={}s",
                        fileId, result.getSize(), result.getDuration());

                // 步骤5: 上传处理后的文件到MinIO
                uploadProcessedFile(tmpOut, dstBucket, dstPath, fileId);

                // 步骤6: 校验上传结果
                StatObjectResponse stat = validateUploadedFile(dstBucket, dstPath, fileId);

                // 步骤7: 更新任务状态为成功（符合您的要求：先改状态，再迁移）
                boolean statusUpdated = mediaProcessService.updateTaskStatus(
                        task.getId(), MediaProcessStatus.SUCCESS, null);
                if (!statusUpdated) {
                    log.warn("⚠️ 任务状态更新失败，fileId={}, taskId={}，继续执行迁移", fileId, task.getId());
                } else {
                    log.info("✅ 任务状态更新为成功，fileId={}, taskId={}", fileId, task.getId());
                }

                // 步骤8: 迁移任务至历史记录（状态更新后删除原记录，写入历史记录）
                boolean historySuccess = mediaProcessService.moveToHistory(task);
                if (!historySuccess) {
                    log.warn("⚠️ 任务迁移历史记录失败，fileId={}，但状态已更新为成功", fileId);
                } else {
                    log.info("✅ 任务迁移历史记录成功，fileId={}", fileId);
                }

                // 步骤9: 更新MediaFiles表
                updateMediaFiles(fileId, dstBucket, dstPath, stat.size());

                // 步骤10: 清理原始文件（如果成功转换为MP4）
                cleanupOriginalFile(srcBucket, srcPath, dstPath, fileId);

                log.info("🎉 视频处理任务全部完成，fileId={}, finalSize={}bytes", fileId, stat.size());

            } finally {
                // 步骤11: 清理临时文件
                cleanupTempFile(tmpOut, fileId);
            }

        } catch (MyBusinessException e) {
            log.error("❌ 视频处理业务异常，fileId={}, err={}", fileId, e.getMessage());
            throw e;
        } catch (Exception e) {
            String errorMsg = "视频处理系统异常: " + e.getMessage();
            log.error("❌ {}", errorMsg, e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, errorMsg);
        }
    }

    /**
     * 执行视频处理核心逻辑
     * <p>
     * 处理策略：
     * 1. 根据任务类型选择处理策略（基于MediaProcessTaskType枚举）
     * 2. CONTAINER_REMUX: 优先重封装，失败时降级到转码
     * 3. FULL_TRANSCODE: 直接执行完整转码
     * 4. 转码使用保守的编码参数，确保兼容性
     *
     * @param task       媒体处理任务
     * @param srcUrl     源文件URL
     * @param outputPath 输出文件路径
     * @return 处理结果
     */
    private Mp4VideoUtil.VideoProcessResult executeVideoProcessing(MediaProcess task, String srcUrl, String outputPath) {
        String fileId = task.getFileId();

        // 步骤1: 从任务中解析任务类型
        MediaProcessTaskType taskType = extractTaskTypeFromTask(task);
        log.info("🎯 开始执行视频处理，fileId={}, taskType={}, description={}",
                fileId, taskType.getEnglishName(), taskType.getDescription());

        // 步骤2: 基于任务类型分支处理
        switch (taskType) {
            case CONTAINER_REMUX:
                return executeContainerRemuxTask(fileId, srcUrl, outputPath);

            case FULL_TRANSCODE:
                return executeFullTranscodeTask(fileId, srcUrl, outputPath);

            default:
                // 未知任务类型，默认执行完整转码
                log.warn("⚠️ 未知任务类型，fileId={}, taskType={}，使用默认转码处理", fileId, taskType);
                return executeFullTranscodeTask(fileId, srcUrl, outputPath);
        }
    }

    /**
     * 从任务中提取任务类型
     *
     * @param task 媒体处理任务
     * @return 任务类型
     */
    private MediaProcessTaskType extractTaskTypeFromTask(MediaProcess task) {
        // 从probe摘要中解析任务类型
        String probeSummary = task.getErrormsg();
        if (StrUtil.isNotBlank(probeSummary)) {
            // 判断是否需要转码
            boolean needsTranscode = false;

            // 检查视频编码
            if (probeSummary.contains("video:")) {
                String videoPart = probeSummary.substring(probeSummary.indexOf("video:"));
                videoPart = videoPart.split(",")[0].trim();
                String videoCodec = videoPart.substring(videoPart.indexOf(":") + 1);
                if (!isTargetVideoCodec(videoCodec)) {
                    needsTranscode = true;
                }
            }

            // 检查音频编码
            if (probeSummary.contains("audio:")) {
                String audioPart = probeSummary.substring(probeSummary.indexOf("audio:"));
                audioPart = audioPart.split(",")[0].trim();
                String audioCodec = audioPart.substring(audioPart.indexOf(":") + 1);
                if (!isTargetAudioCodec(audioCodec)) {
                    needsTranscode = true;
                }
            }

            // 检查容器格式
            boolean needsRemux = false;
            if (probeSummary.contains("container:")) {
                String containerPart = probeSummary.substring(probeSummary.indexOf("container:"));
                containerPart = containerPart.split(",")[0].trim();
                String container = containerPart.substring(containerPart.indexOf(":") + 1);
                if (!container.toLowerCase().contains("mp4")) {
                    needsRemux = true;
                }
            }

            // 根据分析结果确定任务类型
            if (needsTranscode) {
                return MediaProcessTaskType.FULL_TRANSCODE;
            } else if (needsRemux) {
                return MediaProcessTaskType.CONTAINER_REMUX;
            }
        }

        // 默认执行完整转码（安全策略）
        return MediaProcessTaskType.FULL_TRANSCODE;
    }

    /**
     * 执行容器重封装任务
     * <p>
     * 策略：
     * 1. 优先尝试重封装（-c copy，CPU消耗低，质量无损）
     * 2. 重封装失败时自动降级到完整转码
     * 3. 确保任务一定能够完成
     *
     * @param fileId     文件ID
     * @param srcUrl     源文件URL
     * @param outputPath 输出文件路径
     * @return 处理结果
     */
    private Mp4VideoUtil.VideoProcessResult executeContainerRemuxTask(String fileId, String srcUrl, String outputPath) {
        log.info("🔄 执行容器重封装任务，fileId={}", fileId);

        // 步骤1: 尝试重封装处理
        Mp4VideoUtil.VideoProcessResult remuxResult = Mp4VideoUtil.remuxToMp4(ffmpegPath, srcUrl, outputPath);

        if (remuxResult.isOk()) {
            log.info("✅ 容器重封装成功，fileId={}, size={}bytes", fileId, remuxResult.getSize());
            return remuxResult;
        }

        // 步骤2: 重封装失败，降级到完整转码
        log.warn("⚠️ 容器重封装失败，降级到完整转码，fileId={}, err={}", fileId, remuxResult.getErrMsg());
        Mp4VideoUtil.VideoProcessResult transcodeResult = executeFullTranscodeTask(fileId, srcUrl, outputPath);

        if (transcodeResult.isOk()) {
            log.info("✅ 降级转码成功，fileId={}, size={}bytes", fileId, transcodeResult.getSize());
        } else {
            log.error("❌ 降级转码也失败，fileId={}, err={}", fileId, transcodeResult.getErrMsg());
        }

        return transcodeResult;
    }

    /**
     * 执行完整转码任务
     * <p>
     * 策略：
     * 1. 重新编码视频和音频，确保最大兼容性
     * 2. 使用保守的编码参数（H264 + AAC）
     * 3. 平衡质量和文件大小
     *
     * @param fileId     文件ID
     * @param srcUrl     源文件URL
     * @param outputPath 输出文件路径
     * @return 处理结果
     */
    private Mp4VideoUtil.VideoProcessResult executeFullTranscodeTask(String fileId, String srcUrl, String outputPath) {
        log.info("🎬 执行完整转码任务，fileId={}", fileId);

        // 步骤1: 配置转码参数
        Map<String, String> opts = new HashMap<>();
        opts.put("videoCodec", "libx264");  // 使用H264视频编码，兼容性最好
        opts.put("audioCodec", "aac");      // 使用AAC音频编码，MP4标准

        // 步骤2: 执行转码处理
        Mp4VideoUtil.VideoProcessResult transcodeResult = Mp4VideoUtil.transcodeToMp4(ffmpegPath, srcUrl, outputPath, opts);

        if (transcodeResult.isOk()) {
            log.info("✅ 完整转码成功，fileId={}, size={}bytes, duration={}s",
                    fileId, transcodeResult.getSize(), transcodeResult.getDuration());
        } else {
            log.error("❌ 完整转码失败，fileId={}, err={}", fileId, transcodeResult.getErrMsg());
        }

        return transcodeResult;
    }

    /**
     * 上传处理后的文件到MinIO
     *
     * @param tmpFile 临时文件
     * @param bucket  目标桶
     * @param object  目标对象路径
     * @param fileId  文件ID（用于日志）
     * @throws Exception 上传过程中的异常
     */
    private void uploadProcessedFile(File tmpFile, String bucket, String object, String fileId) throws Exception {
        log.debug("开始上传处理后文件，fileId={}, bucket={}, object={}, size={}bytes",
                fileId, bucket, object, tmpFile.length());

        try (FileInputStream fis = new FileInputStream(tmpFile)) {
            PutObjectArgs putArgs = PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(object)
                    .stream(fis, tmpFile.length(), -1)
                    .contentType("video/mp4")
                    .build();

            minioClient.putObject(putArgs);
            log.debug("文件上传完成，fileId={}, bucket={}, object={}", fileId, bucket, object);

        } catch (Exception e) {
            log.error("❌ 文件上传失败，fileId={}, bucket={}, object={}, err={}",
                    fileId, bucket, object, e.getMessage(), e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR,
                    "文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 校验上传后的文件
     *
     * @param bucket 桶名
     * @param object 对象路径
     * @param fileId 文件ID
     * @return 文件统计信息
     * @throws Exception 校验失败异常
     */
    private StatObjectResponse validateUploadedFile(String bucket, String object, String fileId) throws Exception {
        log.debug("开始校验上传文件，fileId={}, bucket={}, object={}", fileId, bucket, object);

        try {
            StatObjectResponse stat = minioClient.statObject(StatObjectArgs.builder().bucket(bucket).object(object).build());

            if (stat == null || stat.size() <= 0) {
                String errorMsg = "上传后文件校验失败，文件大小为0或不存在";
                log.error("❌ {}", errorMsg);
                throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, errorMsg);
            }

            log.info("✅ 文件校验成功，fileId={}, bucket={}, object={}, size={}bytes",
                    fileId, bucket, object, stat.size());

            return stat;

        } catch (MyBusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("❌ 文件校验异常，fileId={}, bucket={}, object={}, err={}",
                    fileId, bucket, object, e.getMessage(), e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR,
                    "文件校验异常: " + e.getMessage());
        }
    }

    /**
     * 更新MediaFiles表记录
     * <p>
     * 业务逻辑：
     * 1. 优先更新已存在的记录（正常上传流程）
     * 2. 如果记录不存在，创建新记录（手动转码场景）
     * 3. 确保转码后的MP4文件都能在系统中查询到
     *
     * @param fileId   文件ID
     * @param bucket   存储桶
     * @param filePath 文件路径
     * @param fileSize 文件大小
     */
    private void updateMediaFiles(String fileId, String bucket, String filePath, long fileSize) {
        try {
            log.debug("开始更新MediaFiles记录，fileId={}, bucket={}, filePath={}, size={}bytes",
                    fileId, bucket, filePath, fileSize);

            MediaFiles mediaFile = mediaFilesService.getById(fileId);

            if (mediaFile != null) {
                // 场景1: 记录存在 - 更新现有记录
                updateExistingMediaFile(mediaFile, bucket, filePath, fileSize);
            } else {
                // 场景2: 记录不存在 - 创建新记录（手动转码MinIO中的文件）
                createNewMediaFile(fileId, bucket, filePath, fileSize);
            }

        } catch (Exception e) {
            log.error("❌ 更新MediaFiles记录失败，fileId={}, err={}", fileId, e.getMessage(), e);
        }
    }

    /**
     * 更新已存在的MediaFiles记录
     *
     * @param mediaFile 现有记录
     * @param bucket    存储桶
     * @param filePath  文件路径
     * @param fileSize  文件大小
     */
    private void updateExistingMediaFile(MediaFiles mediaFile, String bucket, String filePath, long fileSize) {
        try {
            // 更新文件信息为处理后的MP4文件
            mediaFile.setFilePath(filePath);
            mediaFile.setUrl("/" + bucket + "/" + filePath);
            mediaFile.setFileSize(fileSize);

            boolean updated = mediaFilesService.updateById(mediaFile);
            if (updated) {
                log.info("✅ MediaFiles记录更新成功，fileId={}, size={}bytes", mediaFile.getId(), fileSize);
            } else {
                log.warn("⚠️ MediaFiles记录更新失败，fileId={}", mediaFile.getId());
            }
        } catch (Exception e) {
            log.error("❌ 更新现有MediaFiles记录异常，fileId={}, err={}", mediaFile.getId(), e.getMessage(), e);
        }
    }

    /**
     * 创建新的MediaFiles记录
     * <p>
     * 使用场景：
     * 1. 手动触发MinIO中文件的转码
     * 2. 数据库中没有对应的原始记录
     * 3. 确保转码后的文件能够在系统中查询和使用
     *
     * @param fileId   文件ID
     * @param bucket   存储桶
     * @param filePath 文件路径
     * @param fileSize 文件大小
     */
    private void createNewMediaFile(String fileId, String bucket, String filePath, long fileSize) {
        try {
            log.info("🆕 MediaFiles记录不存在，创建新记录，fileId={}, bucket={}, filePath={}",
                    fileId, bucket, filePath);

            MediaFiles newMediaFile = new MediaFiles();
            // 重要：需要同时设置两个字段
            newMediaFile.setId(fileId);                 // 主键ID
            newMediaFile.setFileId(fileId);             // 文件ID字段 (修复SQL错误)
            newMediaFile.setCompanyId(1232141425L);     // 默认公司ID
            newMediaFile.setFilename(fileId + ".mp4");  // 使用文件ID作为文件名
            newMediaFile.setFileType("001002");         // 文件类型：视频
            newMediaFile.setTags("课程视频2");           // 标签
            newMediaFile.setBucket(bucket);             // 存储桶
            newMediaFile.setFilePath(filePath);         // 文件路径
            newMediaFile.setUrl("/" + bucket + "/" + filePath); // 访问URL
            newMediaFile.setFileSize(fileSize);         // 文件大小
            newMediaFile.setAuditStatus("002002");      // 审核状态：002002-未审核
            newMediaFile.setStatus("1");                // 状态：1-正常

            boolean created = mediaFilesService.save(newMediaFile);
            if (created) {
                log.info("✅ MediaFiles记录创建成功，fileId={}, size={}bytes", fileId, fileSize);
            } else {
                log.warn("⚠️ MediaFiles记录创建失败，fileId={}", fileId);
            }
        } catch (Exception e) {
            log.error("❌ 创建MediaFiles记录异常，fileId={}, err={}", fileId, e.getMessage(), e);
        }
    }

    /**
     * 处理任务失败情况
     * <p>
     * 处理步骤：
     * 1. 记录详细的错误信息
     * 2. 更新任务状态为失败
     * 3. 记录错误信息到数据库
     *
     * @param task 失败的任务
     * @param e    异常信息
     */
    private void handleTaskFailure(MediaProcess task, Exception e) {
        String taskId = task.getId().toString();
        String fileId = task.getFileId();
        String errorMessage = e.getMessage();

        log.error("❌ 视频处理任务失败，taskId={}, fileId={}, err={}", taskId, fileId, errorMessage);

        try {
            // 更新任务状态为失败，并记录错误信息
            boolean updated = mediaProcessService.updateTaskStatus(
                    task.getId(), MediaProcessStatus.FAILED, errorMessage);

            if (updated) {
                log.info("✅ 失败任务状态更新成功，taskId={}, fileId={}", taskId, fileId);
            } else {
                log.warn("⚠️ 失败任务状态更新失败，taskId={}, fileId={}", taskId, fileId);
            }

        } catch (Exception updateEx) {
            // 状态更新失败，记录错误但不影响主流程
            log.error("❌ 更新失败任务状态异常，taskId={}, fileId={}, err={}",
                    taskId, fileId, updateEx.getMessage(), updateEx);
        }
    }

    /**
     * 检查视频编码是否为目标格式
     *
     * @param codec 视频编码名称（如：h264, avc, mpeg4等）
     * @return true-是目标编码，false-不是目标编码
     */
    private boolean isTargetVideoCodec(String codec) {
        if (StrUtil.isBlank(codec)) return false;
        String normalized = codec.toLowerCase();
        return normalized.equals("h264") || normalized.equals("avc") || normalized.equals("mpeg4");
    }

    /**
     * 检查音频编码是否为目标格式
     *
     * @param codec 音频编码名称（如：aac, mp3等）
     * @return true-是目标编码，false-不是目标编码
     */
    private boolean isTargetAudioCodec(String codec) {
        if (StrUtil.isBlank(codec)) return false;
        String normalized = codec.toLowerCase();
        return normalized.equals("aac") || normalized.equals("mp3");
    }

    /**
     * 清理临时文件
     *
     * @param tempFile 临时文件
     * @param fileId   文件ID（用于日志）
     */
    private void cleanupTempFile(File tempFile, String fileId) {
        try {
            if (tempFile.exists()) {
                boolean deleted = tempFile.delete();
                if (deleted) {
                    log.debug("临时文件清理成功，fileId={}, path={}", fileId, tempFile.getAbsolutePath());
                } else {
                    log.warn("⚠️ 临时文件清理失败，fileId={}, path={}", fileId, tempFile.getAbsolutePath());
                }
            } else {
                log.debug("临时文件不存在，无需清理，fileId={}, path={}", fileId, tempFile.getAbsolutePath());
            }
        } catch (Exception e) {
            log.warn("⚠️ 清理临时文件异常，fileId={}, path={}, err={}",
                    fileId, tempFile.getAbsolutePath(), e.getMessage());
        }
    }

    /**
     * 清理原始文件
     * <p>
     * 业务逻辑：
     * 1. 仅当原始文件是AVI格式且成功转换为MP4时才删除
     * 2. 避免删除非AVI格式的原始文件
     * 3. 删除失败不影响主流程，仅记录日志
     * 4. 节省MinIO存储空间，只保留最终的MP4文件
     *
     * @param srcBucket 原始文件存储桶
     * @param srcPath   原始文件路径
     * @param dstPath   目标文件路径（MP4）
     * @param fileId    文件ID（用于日志）
     */
    private void cleanupOriginalFile(String srcBucket, String srcPath, String dstPath, String fileId) {
        // 检查是否应该清理原始文件
        if (!shouldCleanupOriginalFile(srcPath, dstPath)) {
            log.debug("🔍 跳过原始文件清理，fileId={}, src={}, dst={}", fileId, srcPath, dstPath);
            return;
        }

        log.info("🗑️ 开始清理原始文件，fileId={}, src={}/{}, fileType={}",
                fileId, srcBucket, srcPath, getFileExtension(srcPath));

        try {
            // 删除MinIO中的原始文件
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(srcBucket)
                            .object(srcPath)
                            .build()
            );

            log.info("✅ 原始文件清理成功，fileId={}, deleted={}/{}, 保留MP4={}",
                    fileId, srcBucket, srcPath, dstPath);

        } catch (Exception e) {
            // 删除失败不影响主流程，仅记录警告日志
            log.warn("⚠️ 原始文件清理失败，fileId={}, src={}/{}, err={}",
                    fileId, srcBucket, srcPath, e.getMessage());
        }
    }

    /**
     * 判断是否应该清理原始文件
     * <p>
     * 清理条件：
     * 1. 原始文件必须是AVI格式
     * 2. 目标文件必须是MP4格式
     * 3. 两个文件不能是同一个文件
     *
     * @param srcPath 原始文件路径
     * @param dstPath 目标文件路径
     * @return true-应该清理，false-不应该清理
     */
    private boolean shouldCleanupOriginalFile(String srcPath, String dstPath) {
        // 基本校验
        if (StrUtil.isBlank(srcPath) || StrUtil.isBlank(dstPath)) {
            return false;
        }

        // 不能是同一个文件
        if (srcPath.equals(dstPath)) {
            return false;
        }

        // 只有AVI转MP4才清理原始文件
        boolean isAviFile = isAviFile(srcPath);
        boolean isMp4File = isMp4File(dstPath);

        log.debug("文件格式检查，srcPath={}, isAvi={}, dstPath={}, isMp4={}",
                srcPath, isAviFile, dstPath, isMp4File);

        return isAviFile && isMp4File;
    }

    /**
     * 检查文件是否为AVI格式
     *
     * @param filePath 文件路径
     * @return true-AVI格式，false-非AVI格式
     */
    private boolean isAviFile(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            return false;
        }
        return filePath.toLowerCase().endsWith(".avi");
    }

    /**
     * 检查文件是否为MP4格式
     *
     * @param filePath 文件路径
     * @return true-MP4格式，false-非MP4格式
     */
    private boolean isMp4File(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            return false;
        }
        return filePath.toLowerCase().endsWith(".mp4");
    }

    /**
     * 获取文件扩展名
     *
     * @param filePath 文件路径
     * @return 文件扩展名（包含点号），如：".avi", ".mp4"
     */
    private String getFileExtension(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            return "";
        }
        int lastDotIndex = filePath.lastIndexOf('.');
        return lastDotIndex >= 0 ? filePath.substring(lastDotIndex).toLowerCase() : "";
    }
}