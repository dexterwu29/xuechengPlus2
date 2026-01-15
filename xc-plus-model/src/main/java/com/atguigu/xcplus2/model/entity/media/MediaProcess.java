package com.atguigu.xcplus2.model.entity.media;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 *
 * @TableName media_process
 */
@TableName(value = "media_process")
@Data
public class MediaProcess implements Serializable {
    /**
     *
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 文件标识
     */
    private String fileId;

    /**
     * 文件名称
     */
    private String filename;

    /**
     * 存储桶
     */
    private String bucket;

    /**
     * 存储路径
     */
    private String filePath;

    /**
     * 状态, 1:待处理, 4:处理中, 2:处理成功, 3:处理失败
     * 对应MediaProcessStatus枚举：
     * - PENDING(1): 待处理，可被抢占
     * - PROCESSING(4): 处理中，任务被抢占，其他执行器不可触及
     * - SUCCESS(2): 处理成功，任务完成，将迁移至历史记录
     * - FAILED(3): 处理失败，任务失败，等待人工或后续重试
     */
    private String status;

    /**
     * 上传时间 - 插入时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createDate;

    /**
     * 完成时间 - 更新时自动填充（特别是成功/失败状态时）
     */
    @TableField(fill = FieldFill.UPDATE)
    private Date finishDate;

    /**
     * 媒资文件访问地址
     */
    private String url;

    /**
     * 失败原因
     */
    private String errormsg;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}