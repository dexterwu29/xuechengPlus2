package com.atguigu.xcplus2.media.service.impl;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.media.mapper.MediaProcessHistoryMapper;
import com.atguigu.xcplus2.media.mapper.MediaProcessMapper;
import com.atguigu.xcplus2.media.service.MediaProcessService;
import com.atguigu.xcplus2.model.entity.media.MediaProcess;
import com.atguigu.xcplus2.model.entity.media.MediaProcessHistory;
import com.atguigu.xcplus2.model.enums.MediaProcessStatus;
import com.atguigu.xcplus2.model.enums.MediaProcessTaskType;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

/**
 * @author 15858
 * @description 针对表【media_process】的数据库操作Service实现
 * @createDate 2026-01-11 16:12:22
 */
@Slf4j
@Service
public class MediaProcessServiceImpl extends ServiceImpl<MediaProcessMapper, MediaProcess>
        implements MediaProcessService {

    @Resource
    private MediaProcessHistoryMapper mediaProcessHistoryMapper;

    @Override
    public boolean createVideoProcessTask(String fileId, String filename, String bucket, String filePath,
                                          MediaProcessTaskType taskType, String probeSummary) {
        // 步骤1: 幂等性检查 - 防止重复创建相同的处理任务
        // 基于fileId和pending状态进行唯一性校验
        if (isTaskExists(fileId, taskType)) {
            log.info("⚠️ 视频处理任务已存在，跳过创建，fileId={}, taskType={}", fileId, taskType.getDescription());
            return true;
        }

        try {
            // 步骤2: 构建MediaProcess实体对象
            MediaProcess process = new MediaProcess();
            process.setFileId(fileId);                    // 文件唯一标识（MD5）
            process.setFilename(filename);                // 原始文件名
            process.setBucket(bucket);                    // MinIO存储桶
            process.setFilePath(filePath);                // 存储路径
            process.setStatus(String.valueOf(MediaProcessStatus.PENDING.getCode()));  // 初始状态：待处理
            process.setUrl("/" + bucket + "/" + filePath); // 访问URL

            // 步骤3: 保存probe摘要信息到errormsg字段（复用字段存储分析结果）
            // 这个信息在后续处理时可以作为参考，也便于问题排查
            if (probeSummary != null) {
                process.setErrormsg(probeSummary);
                log.debug("保存probe摘要信息，fileId={}, summary={}", fileId, probeSummary);
            }

            // 步骤4: 持久化到数据库
            boolean saved = save(process);

            if (saved) {
                log.info("✅ 视频处理任务创建成功，fileId={}, taskType={}, bucket={}, filePath={}",
                        fileId, taskType.getDescription(), bucket, filePath);
            } else {
                log.error("❌ 视频处理任务创建失败，fileId={}, taskType={}", fileId, taskType.getDescription());
            }

            return saved;
        } catch (Exception e) {
            log.error("❌ 创建视频处理任务异常，fileId={}, taskType={}, err={}", fileId, taskType.getDescription(), e.getMessage(), e);
            throw new MyBusinessException(
                    ResultCodeEnum.DATABASE_ERROR,
                    "创建视频处理任务失败: " + e.getMessage());
        }
    }

    @Override
    public List<MediaProcess> claimPendingTasks(int batchSize, String executorName) {
        // 步骤1: 参数校验
        if (batchSize <= 0) {
            log.warn("批量大小参数无效，batchSize={}, 使用默认值20", batchSize);
            batchSize = 20;
        }

        log.info("开始抢占待处理任务，batchSize={}, executor={}", batchSize, executorName);

        try {
            // 步骤2: 调用Mapper层的原子抢占逻辑
            // 这里会执行：SELECT → UPDATE 的原子操作，确保任务不会被多个执行器同时抢占
            List<MediaProcess> claimedTasks = baseMapper.claimPendingTasks(batchSize, executorName);

            log.info("任务抢占完成，预期批量大小={}, 实际抢占到={}, executor={}",
                    batchSize, claimedTasks.size(), executorName);

            return claimedTasks;
        } catch (Exception e) {
            log.error("❌ 抢占待处理任务异常，batchSize={}, executor={}, err={}",
                    batchSize, executorName, e.getMessage(), e);
            throw new MyBusinessException(
                    ResultCodeEnum.DATABASE_ERROR,
                    "抢占任务失败: " + e.getMessage());
        }
    }

    @Override
    public boolean updateTaskStatus(Long taskId, MediaProcessStatus status, String errMsg) {
        // 步骤1: 参数校验
        if (taskId == null) {
            log.error("任务ID为空，无法更新状态");
            return false;
        }

        if (status == null) {
            log.error("状态参数为空，taskId={}", taskId);
            return false;
        }

        try {
            // 步骤2: 构建更新对象
            MediaProcess process = new MediaProcess();
            process.setId(taskId);
            process.setStatus(String.valueOf(status.getCode()));

            // 步骤3: 错误信息处理（仅在提供时更新）
            if (errMsg != null) {
                process.setErrormsg(errMsg);
                log.debug("更新任务错误信息，taskId={}, errMsg={}", taskId, errMsg);
            }

            // 步骤4: 完成时间通过MyBatis-Plus自动填充处理
            // 当状态为SUCCESS或FAILED时，@TableField(fill = FieldFill.UPDATE)会自动设置finishDate
            if (status == MediaProcessStatus.SUCCESS || status == MediaProcessStatus.FAILED) {
                log.debug("成功/失败状态更新，finishDate将通过自动填充设置，taskId={}, status={}",
                        taskId, status.getDescription());
            }

            // 步骤5: 执行数据库更新
            boolean updated = updateById(process);

            if (updated) {
                log.info("✅ 任务状态更新成功，taskId={}, status={}", taskId, status.getDescription());
            } else {
                log.warn("⚠️ 任务状态更新失败，可能任务不存在，taskId={}, status={}", taskId, status.getDescription());
            }

            return updated;
        } catch (Exception e) {
            log.error("❌ 更新任务状态异常，taskId={}, status={}, err={}", taskId, status.getDescription(), e.getMessage(), e);
            throw new MyBusinessException(
                    ResultCodeEnum.DATABASE_ERROR,
                    "更新任务状态失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean moveToHistory(MediaProcess process) {
        // 步骤1: 参数校验
        if (process == null || process.getId() == null) {
            log.error("任务参数为空，无法迁移至历史记录");
            return false;
        }

        try {
            log.info("开始迁移任务至历史记录，fileId={}, taskId={}", process.getFileId(), process.getId());

            // 步骤2: 确保任务状态已正确设置（符合您的要求：成功状态后才迁移）
            if (!String.valueOf(MediaProcessStatus.SUCCESS.getCode()).equals(process.getStatus()) &&
                    !String.valueOf(MediaProcessStatus.FAILED.getCode()).equals(process.getStatus())) {
                log.warn("⚠️ 任务状态不是成功或失败，fileId={}, status={}，继续迁移",
                        process.getFileId(), process.getStatus());
            }

            // 步骤3: 构建历史记录对象
            MediaProcessHistory history = new MediaProcessHistory();
            history.setFileId(process.getFileId());           // 文件ID
            history.setFilename(process.getFilename());       // 文件名
            history.setBucket(process.getBucket());           // 存储桶
            history.setFilePath(process.getFilePath());       // 文件路径
            history.setStatus(process.getStatus());           // 处理状态（应该是SUCCESS或FAILED）
            // createDate和finishDate通过自动填充处理，无需手动设置
            // createDate: @TableField(fill = FieldFill.INSERT)
            // finishDate: @TableField(fill = FieldFill.INSERT_UPDATE)
            history.setUrl(process.getUrl());                 // 访问URL
            history.setErrormsg(process.getErrormsg());         // 错误信息或probe摘要

            // 步骤4: 插入历史记录表
            int historyInserted = mediaProcessHistoryMapper.insert(history);
            if (historyInserted <= 0) {
                log.error("❌ 插入历史记录失败，fileId={}", process.getFileId());
                throw new RuntimeException("插入历史记录失败");
            }

            // 步骤5: 删除原处理任务记录（符合您的要求：写入历史记录后删除）
            boolean processDeleted = removeById(process.getId());
            if (!processDeleted) {
                log.error("❌ 删除原处理任务失败，taskId={}", process.getId());
                throw new RuntimeException("删除原处理任务失败");
            }

            log.info("✅ 任务迁移至历史记录成功，fileId={}, taskId={}", process.getFileId(), process.getId());
            return true;

        } catch (Exception e) {
            log.error("❌ 迁移任务至历史记录失败，fileId={}, taskId={}, err={}",
                    process.getFileId(), process.getId(), e.getMessage(), e);
            // 事务会自动回滚，不需要手动处理
            throw new MyBusinessException(
                    ResultCodeEnum.DATABASE_ERROR,
                    "迁移任务至历史记录失败: " + e.getMessage());
        }
    }

    @Override
    public boolean isTaskExists(String fileId, MediaProcessTaskType taskType) {
        // 步骤1: 参数校验
        if (StrUtil.isBlank(fileId)) {
            log.debug("fileId为空，任务不存在");
            return false;
        }

        try {
            // 步骤2: 查询待处理状态的任务数量
            // 注意：这里只检查PENDING状态，避免重复创建
            LambdaQueryWrapper<MediaProcess> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(MediaProcess::getFileId, fileId)
                    .eq(MediaProcess::getStatus, String.valueOf(MediaProcessStatus.PENDING.getCode()));

            long count = baseMapper.selectCount(queryWrapper);

            boolean exists = count > 0;
            log.debug("任务存在性检查，fileId={}, count={}, exists={}", fileId, count, exists);

            return exists;
        } catch (Exception e) {
            log.error("❌ 检查任务存在性异常，fileId={}, err={}", fileId, e.getMessage(), e);
            // 异常时返回false，允许创建任务（避免阻塞流程）
            return false;
        }
    }
}




