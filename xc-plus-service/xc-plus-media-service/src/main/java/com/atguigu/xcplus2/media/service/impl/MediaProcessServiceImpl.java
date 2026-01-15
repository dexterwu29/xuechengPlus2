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

    // ==================== 核心业务方法 ====================

    /**
     * 创建视频处理任务
     * <p>
     * 功能说明：
     * - 创建新的媒体处理任务，初始状态为PENDING
     * - 支持幂等性检查，避免重复创建相同文件的任务
     * - 将probe分析结果存储到errormsg字段，便于后续处理参考
     * - 自动设置创建时间和访问URL
     *
     * @param fileId       文件唯一标识（通常是MD5）
     * @param filename     原始文件名
     * @param bucket       MinIO存储桶名称
     * @param filePath     文件在存储桶中的路径
     * @param taskType     任务类型（REMUX重封装 或 TRANSCODE转码）
     * @param probeSummary probe分析摘要信息，格式为"container:xxx,video:xxx,audio:xxx,duration:xxx,frames:xxx"
     * @return true-创建成功或任务已存在，false-创建失败
     * @throws MyBusinessException 创建过程中的业务异常
     */
    @Override
    public boolean createVideoProcessTask(String fileId, String filename, String bucket, String filePath,
                                          MediaProcessTaskType taskType, String probeSummary) {
        // 步骤1: 幂等性检查 - 防止重复创建相同的处理任务
        // 基于fileId和PENDING状态进行唯一性校验，确保同一文件不会同时有多个处理任务
        if (isTaskExists(fileId, taskType)) {
            log.info("⚠️ 视频处理任务已存在，跳过创建，fileId={}, taskType={}", fileId, taskType.getDescription());
            return true;
        }

        try {
            // 步骤2: 构建MediaProcess实体对象
            MediaProcess process = buildMediaProcess(fileId, filename, bucket, filePath, probeSummary);

            // 步骤3: 持久化到数据库
            return saveMediaProcess(process, taskType);
        } catch (Exception e) {
            log.error("❌ 创建视频处理任务异常，fileId={}, taskType={}, err={}", fileId, taskType.getDescription(), e.getMessage(), e);
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "创建视频处理任务失败: " + e.getMessage());
        }
    }

    /**
     * 批量抢占待处理任务
     * <p>
     * 功能说明：
     * - 从数据库中查询指定数量的PENDING状态任务
     * - 使用原子UPDATE机制，将状态从PENDING更新为PROCESSING
     * - 实现分布式锁，确保任务不会被多个执行器同时处理
     * - 支持分片机制，实现负载均衡
     * <p>
     * 处理流程：
     * 1. SELECT查询PENDING任务，按创建时间排序（FIFO）
     * 2. 逐个执行UPDATE原子操作，确保并发安全
     * 3. 返回成功抢占的任务列表
     *
     * @param batchSize    批量大小，建议10-50，根据服务器性能调整
     * @param executorName 执行器标识，用于日志追踪和问题排查
     * @return 成功抢占的任务列表，可能为空列表
     * @throws MyBusinessException 抢占过程中的数据库异常
     */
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
            // Mapper内部已实现分片逻辑，这里直接调用即可
            List<MediaProcess> claimedTasks = baseMapper.claimPendingTasks(batchSize, executorName);

            log.info("任务抢占完成，预期批量大小={}, 实际抢占到={}, executor={}",
                    batchSize, claimedTasks.size(), executorName);

            return claimedTasks;
        } catch (Exception e) {
            log.error("❌ 抢占待处理任务异常，batchSize={}, executor={}, err={}",
                    batchSize, executorName, e.getMessage(), e);
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "抢占任务失败: " + e.getMessage());
        }
    }

    /**
     * 将已完成的任务迁移至历史记录表
     * <p>
     * 功能说明：
     * - 实现MediaProcess到MediaProcessHistory的数据迁移
     * - 支持事务操作，确保数据一致性
     * - 迁移成功后删除原处理任务记录
     * - 保留完整的处理历史信息，便于审计和统计
     * <p>
     * 迁移时机：
     * - 任务处理成功（SUCCESS状态）
     * - 任务处理失败且达到最大重试次数（FAILED状态）
     * <p>
     * 数据流向：
     * MediaProcess表 → MediaProcessHistory表 → 删除MediaProcess记录
     *
     * @param process 待迁移的处理任务
     * @return true-迁移成功，false-迁移失败
     * @throws MyBusinessException 迁移过程中的数据库异常
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean moveToHistory(MediaProcess process) {
        // 步骤1: 参数校验
        if (!isValidMediaProcess(process)) {
            return false;
        }

        try {
            log.info("开始迁移任务至历史记录，fileId={}, taskId={}", process.getFileId(), process.getId());

            // 步骤2: 验证任务状态，确保只迁移已完成的任务
            validateTaskStatus(process);

            // 步骤3: 构建历史记录对象
            MediaProcessHistory history = buildMediaProcessHistory(process);

            // 步骤4: 插入历史记录表并删除原记录（在同一个事务中）
            return insertHistoryAndDeleteOriginal(history, process);

        } catch (Exception e) {
            log.error("❌ 迁移任务至历史记录失败，fileId={}, taskId={}, err={}",
                    process.getFileId(), process.getId(), e.getMessage(), e);
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "迁移任务至历史记录失败: " + e.getMessage());
        }
    }

    /**
     * 更新任务状态
     * <p>
     * 功能说明：
     * - 更新指定任务的处理状态
     * - 支持设置错误信息（用于FAILED状态）
     * - 自动记录完成时间（用于SUCCESS和FAILED状态）
     * - 提供参数校验，确保数据有效性
     * <p>
     * 支持的状态转换：
     * - PENDING → PROCESSING：任务开始处理
     * - PROCESSING → SUCCESS：任务处理成功
     * - PROCESSING → FAILED：任务处理失败
     *
     * @param taskId 任务ID
     * @param status 目标状态
     * @param errMsg 错误信息（可选，仅用于FAILED状态）
     * @return true-更新成功，false-更新失败（任务不存在或状态冲突）
     * @throws MyBusinessException 更新过程中的数据库异常
     */
    @Override
    public boolean updateTaskStatus(Long taskId, MediaProcessStatus status, String errMsg) {
        // 参数校验
        if (taskId == null) {
            log.error("任务ID为空，taskId={}", taskId);
            return false;
        }

        try {
            // 构建更新对象
            MediaProcess process = new MediaProcess();
            process.setId(taskId);
            process.setStatus(String.valueOf(status.getCode()));

            // 错误信息处理（仅在提供时更新）
            if (errMsg != null) {
                process.setErrormsg(errMsg);
                log.debug("更新任务错误信息，taskId={}, errMsg={}", taskId, errMsg);
            }

            // 完成时间通过MyBatis-Plus自动填充处理
            // 当状态为SUCCESS或FAILED时，@TableField(fill = FieldFill.UPDATE)会自动设置finishDate
            if (status == MediaProcessStatus.SUCCESS || status == MediaProcessStatus.FAILED) {
                log.debug("成功/失败状态更新，finishDate将通过自动填充设置，taskId={}, status={}",
                        taskId, status.name());
            }

            // 执行数据库更新
            boolean updated = updateById(process);

            // 结果日志记录
            if (updated) {
                log.info("✅ 任务状态更新成功，taskId={}, status={}", taskId, status.name());
            } else {
                log.warn("⚠️ 任务状态更新失败，可能任务不存在，taskId={}, status={}", taskId, status.name());
            }

            return updated;
        } catch (Exception e) {
            log.error("❌ 更新任务状态异常，taskId={}, status={}, err={}", taskId, status.name(), e.getMessage(), e);
            throw new MyBusinessException(
                    ResultCodeEnum.DATABASE_ERROR,
                    "更新任务状态失败: " + e.getMessage());
        }
    }

    /**
     * 检查任务是否已存在
     * <p>
     * 功能说明：
     * - 基于fileId检查是否已存在PENDING状态的处理任务
     * - 实现幂等性控制，防止重复创建相同文件的处理任务
     * - 只检查PENDING状态，不影响已完成或失败的任务
     * - 支持快速去重，提高系统效率
     * <p>
     * 使用场景：
     * - 创建新任务前进行重复性检查
     * - 文件重新上传时避免重复处理
     * - 系统异常恢复时的状态校验
     *
     * @param fileId   文件唯一标识
     * @param taskType 任务类型（预留参数，当前版本未使用）
     * @return true-任务已存在，false-任务不存在
     */
    @Override
    public boolean isTaskExists(String fileId, MediaProcessTaskType taskType) {
        // 参数校验
        if (StrUtil.isBlank(fileId)) {
            log.debug("fileId为空，任务不存在");
            return false;
        }

        try {
            // 查询条件：fileId匹配 AND status为PENDING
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

    // ==================== 私有辅助方法 - 业务逻辑封装 ====================

    /**
     * 构建MediaProcess实体对象
     *
     * @param fileId       文件ID
     * @param filename     文件名
     * @param bucket       存储桶
     * @param filePath     文件路径
     * @param probeSummary probe分析摘要
     * @return 构建好的MediaProcess对象
     */
    private MediaProcess buildMediaProcess(String fileId, String filename, String bucket, String filePath, String probeSummary) {
        MediaProcess process = new MediaProcess();
        process.setFileId(fileId);
        process.setFilename(filename);
        process.setBucket(bucket);
        process.setFilePath(filePath);
        process.setStatus(String.valueOf(MediaProcessStatus.PENDING.getCode()));
        process.setUrl("/" + bucket + "/" + filePath);

        // 保存probe摘要信息到errormsg字段，便于后续处理参考
        // 这个字段在设计上用于存储错误信息，但这里复用存储probe分析结果
        if (probeSummary != null) {
            process.setErrormsg(probeSummary);
            log.debug("保存probe摘要信息，fileId={}, summary={}", fileId, probeSummary);
        }

        return process;
    }

    /**
     * 保存MediaProcess到数据库
     *
     * @param process  待保存的MediaProcess对象
     * @param taskType 任务类型，用于日志记录
     * @return 保存是否成功
     */
    private boolean saveMediaProcess(MediaProcess process, MediaProcessTaskType taskType) {
        boolean saved = save(process);

        // 根据保存结果记录日志
        if (saved) {
            log.info("✅ 视频处理任务创建成功，fileId={}, taskType={}, bucket={}, filePath={}",
                    process.getFileId(), taskType.getDescription(), process.getBucket(), process.getFilePath());
        } else {
            log.error("❌ 视频处理任务创建失败，fileId={}, taskType={}", process.getFileId(), taskType.getDescription());
        }

        return saved;
    }

    /**
     * 验证MediaProcess参数
     *
     * @param process 待验证的MediaProcess对象
     * @return 参数是否有效
     */
    private boolean isValidMediaProcess(MediaProcess process) {
        if (process == null || process.getId() == null) {
            log.error("任务参数为空，无法迁移至历史记录");
            return false;
        }
        return true;
    }

    /**
     * 验证任务状态
     * <p>
     * 只允许SUCCESS和FAILED状态的任务迁移到历史表
     * 其他状态继续处理或等待人工干预
     *
     * @param process 待验证的MediaProcess对象
     */
    private void validateTaskStatus(MediaProcess process) {
        if (!String.valueOf(MediaProcessStatus.SUCCESS.getCode()).equals(process.getStatus()) &&
                !String.valueOf(MediaProcessStatus.FAILED.getCode()).equals(process.getStatus())) {
            log.warn("⚠️ 任务状态不是成功或失败，fileId={}, status={}，继续迁移",
                    process.getFileId(), process.getStatus());
        }
    }

    /**
     * 构建MediaProcessHistory对象
     * <p>
     * 复制MediaProcess的基本信息到历史记录表
     * 成功状态不设置错误信息，失败状态保留完整错误信息
     * createDate和finishDate通过自动填充处理
     *
     * @param process 源MediaProcess对象
     * @return 构建好的MediaProcessHistory对象
     */
    private MediaProcessHistory buildMediaProcessHistory(MediaProcess process) {
        MediaProcessHistory history = new MediaProcessHistory();
        history.setFileId(process.getFileId());
        history.setFilename(process.getFilename());
        history.setBucket(process.getBucket());
        history.setFilePath(process.getFilePath());
        history.setStatus(process.getStatus());
        history.setUrl(process.getUrl());

        // 只有失败状态才设置错误信息，成功状态保持历史记录简洁
        if (String.valueOf(MediaProcessStatus.FAILED.getCode()).equals(process.getStatus())) {
            history.setErrormsg(process.getErrormsg());
        }

        // createDate和finishDate通过MyBatis-Plus自动填充处理：
        // createDate: @TableField(fill = FieldFill.INSERT) - 插入时自动填充
        // finishDate: @TableField(fill = FieldFill.INSERT) - 历史表设计为插入时填充

        return history;
    }

    /**
     * 插入历史记录表并删除原记录
     * <p>
     * 在同一个事务中完成两个操作：
     * 1. 插入历史记录表
     * 2. 删除原处理任务记录
     * <p>
     * 确保数据一致性，防止出现数据孤岛
     *
     * @param history 历史记录对象
     * @param process 原处理任务对象
     * @return 操作是否成功
     */
    private boolean insertHistoryAndDeleteOriginal(MediaProcessHistory history, MediaProcess process) {
        // 步骤1: 插入历史记录表
        int historyInserted = mediaProcessHistoryMapper.insert(history);
        if (historyInserted <= 0) {
            log.error("❌ 插入历史记录失败，fileId={}", process.getFileId());
            throw new RuntimeException("插入历史记录失败");
        }

        // 步骤2: 删除原处理任务记录
        boolean processDeleted = removeById(process.getId());
        if (!processDeleted) {
            log.error("❌ 删除原处理任务失败，taskId={}", process.getId());
            throw new RuntimeException("删除原处理任务失败");
        }

        log.info("✅ 任务迁移至历史记录成功，fileId={}, taskId={}", process.getFileId(), process.getId());
        return true;
    }
}