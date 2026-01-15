package com.atguigu.xcplus2.media.service;

import com.atguigu.xcplus2.model.entity.media.MediaProcess;
import com.atguigu.xcplus2.model.enums.MediaProcessStatus;
import com.atguigu.xcplus2.model.enums.MediaProcessTaskType;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 媒体处理任务服务接口
 * <p>
 * 功能说明：
 * - 提供视频处理任务的完整生命周期管理
 * - 支持任务的创建、抢占、状态更新和历史记录管理
 * - 实现幂等性检查，防止重复任务创建
 * - 提供原子操作，确保并发安全
 *
 * @author 15858
 * @description 针对表【media_process】的数据库操作Service
 * @createDate 2026-01-11 16:12:22
 */
public interface MediaProcessService extends IService<MediaProcess> {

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
     * @throws com.atguigu.xcplus2.common.exception.MyBusinessException 创建过程中的业务异常
     */
    boolean createVideoProcessTask(String fileId, String filename, String bucket, String filePath,
                                   MediaProcessTaskType taskType, String probeSummary);

    /**
     * 批量抢占待处理任务
     * <p>
     * 功能说明：
     * - 从数据库中查询指定数量的PENDING状态任务
     * - 使用原子更新机制，将状态从PENDING更新为PROCESSING
     * - 确保任务不会被多个执行器同时处理
     * - 支持分布式部署，通过分片机制实现负载均衡
     * <p>
     * 处理流程：
     * 1. SELECT查询指定数量的PENDING任务
     * 2. 逐个执行UPDATE原子操作
     * 3. 返回成功抢占的任务列表
     *
     * @param batchSize    批量大小，建议值10-50
     * @param executorName 执行器标识，用于日志追踪和问题排查
     * @return 成功抢占的任务列表，可能为空列表
     * @throws com.atguigu.xcplus2.common.exception.MyBusinessException 抢占过程中的数据库异常
     */
    List<MediaProcess> claimPendingTasks(int batchSize, String executorName);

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
     * @param errMsg 错误信息（可选，用于FAILED状态）
     * @return true-更新成功，false-更新失败（任务不存在或状态冲突）
     * @throws com.atguigu.xcplus2.common.exception.MyBusinessException 更新过程中的数据库异常
     */
    boolean updateTaskStatus(Long taskId, MediaProcessStatus status, String errMsg);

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
     * 迁移的数据：
     * - 文件基本信息（fileId, filename, bucket, filePath）
     * - 处理状态和时间信息（status, createDate, finishDate）
     * - 访问信息和错误信息（url, errormsg）
     *
     * @param process 待迁移的处理任务
     * @return true-迁移成功，false-迁移失败
     * @throws com.atguigu.xcplus2.common.exception.MyBusinessException 迁移过程中的数据库异常
     */
    boolean moveToHistory(MediaProcess process);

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
     * - 在创建新任务前进行重复性检查
     * - 文件重新上传时避免重复处理
     * - 系统异常恢复时的状态校验
     *
     * @param fileId   文件唯一标识
     * @param taskType 任务类型（预留参数，当前版本未使用）
     * @return true-任务已存在，false-任务不存在
     */
    boolean isTaskExists(String fileId, MediaProcessTaskType taskType);

}
