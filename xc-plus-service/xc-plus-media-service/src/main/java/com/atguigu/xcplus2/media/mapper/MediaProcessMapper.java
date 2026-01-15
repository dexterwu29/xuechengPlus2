package com.atguigu.xcplus2.media.mapper;

import com.atguigu.xcplus2.model.entity.media.MediaProcess;
import com.atguigu.xcplus2.model.enums.MediaProcessStatus;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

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
     * @param batchSize 批量大小
     * @param pendingStatus 待处理状态码
     * @return 待处理任务列表
     */
    @Select("SELECT * FROM media_process WHERE status = CAST(#{pendingStatus} AS CHAR) LIMIT #{batchSize}")
    List<MediaProcess> selectPendingTasks(@Param("batchSize") int batchSize, 
                                        @Param("pendingStatus") int pendingStatus);

    /**
     * 原子抢占单个任务
     * 使用乐观锁机制，确保任务不会被多个执行器同时抢占
     * 
     * @param taskId 任务ID
     * @param pendingStatus 待处理状态码
     * @param runningStatus 处理中状态码
     * @return 更新的行数（0-抢占失败，1-抢占成功）
     */
    @Update("UPDATE media_process SET status = CAST(#{runningStatus} AS CHAR) WHERE id = #{taskId} AND status = CAST(#{pendingStatus} AS CHAR)")
    int claimTask(@Param("taskId") Long taskId, 
                @Param("pendingStatus") int pendingStatus, 
                @Param("runningStatus") int runningStatus);

    /**
     * 批量抢占待处理任务（默认方法）
     * 实现步骤：
     * 1. 先查询指定数量的待处理任务
     * 2. 逐个尝试原子更新状态（从PENDING到PROCESSING）
     * 3. 返回成功抢占的任务列表
     * 
     * @param batchSize 批量大小
     * @param executorName 执行器名称（用于日志追踪）
     * @return 成功抢占的任务列表
     */
    default List<MediaProcess> claimPendingTasks(int batchSize, String executorName) {
        // 步骤1: 查询待处理任务
        List<MediaProcess> tasks = selectPendingTasks(batchSize, MediaProcessStatus.PENDING.getCode());
        List<MediaProcess> claimedTasks = new java.util.ArrayList<>();
        
        // 步骤2: 逐个原子抢占
        for (MediaProcess task : tasks) {
            // 原子更新：只有状态为PENDING的任务才能被更新为PROCESSING
            int updated = claimTask(task.getId(), 
                                  MediaProcessStatus.PENDING.getCode(), 
                                  MediaProcessStatus.PROCESSING.getCode());
            
            if (updated > 0) {
                // 抢占成功
                claimedTasks.add(task);
            }
            // 抢占失败的任务会被其他执行器处理，这里不需要特殊处理
        }
        
        return claimedTasks;
    }
}




