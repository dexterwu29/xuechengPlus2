package com.atguigu.xcplus2.media.mapper;

import com.atguigu.xcplus2.model.entity.media.MediaProcess;
import com.atguigu.xcplus2.model.enums.MediaProcessStatus;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 15858
 * @description 针对表【media_process】的数据库操作Mapper
 * @createDate 2026-01-11 16:12:22
 * @Entity com.atguigu.xcplus2.model.entity.media.MediaProcess
 */
public interface MediaProcessMapper extends BaseMapper<MediaProcess> {

    /**
     * 查询指定数量的待处理任务
     *
     * @param batchSize     批量大小
     * @param pendingStatus 待处理状态码
     * @return 待处理任务列表
     */
    List<MediaProcess> selectPendingTasks(@Param("batchSize") int batchSize,
                                          @Param("pendingStatus") int pendingStatus);

    /**
     * 原子性地抢占单个任务
     * 使用乐观锁机制，确保任务不会被多个执行器同时抢占
     *
     * @param taskId           任务ID
     * @param pendingStatus    待处理状态码
     * @param processingStatus 处理中状态码
     * @return 更新的行数（0-抢占失败，1-抢占成功）
     */
    int claimTask(@Param("taskId") Long taskId,
                  @Param("pendingStatus") int pendingStatus,
                  @Param("processingStatus") int processingStatus);

    /**
     * 批量抢占待处理任务（默认方法）
     * 实现步骤：
     * 1. 先查询指定数量的待处理任务
     * 2. 逐个尝试原子更新状态（从PENDING到PROCESSING）
     * 3. 返回成功抢占的任务列表
     *
     * @param batchSize    批量大小
     * @param executorName 执行器名称（用于日志追踪）
     * @return 成功抢占的任务列表
     */
    default List<MediaProcess> claimPendingTasks(int batchSize, String executorName) {
        // 使用枚举状态码
        int pendingStatus = MediaProcessStatus.PENDING.getCode();
        int processingStatus = MediaProcessStatus.PROCESSING.getCode();

        // 步骤1: 查询待处理任务
        List<MediaProcess> tasks = selectPendingTasks(batchSize, pendingStatus);
        List<MediaProcess> claimedTasks = new java.util.ArrayList<>();

        // 步骤2: 逐个原子抢占
        for (MediaProcess task : tasks) {
            // 原子更新：只有状态为PENDING的任务才能被更新为PROCESSING
            int updated = claimTask(task.getId(), pendingStatus, processingStatus);

            if (updated > 0) {
                // 抢占成功
                claimedTasks.add(task);
            }
            // 抢占失败的任务会被其他执行器处理，这里不需要特殊处理
        }

        return claimedTasks;
    }

}




