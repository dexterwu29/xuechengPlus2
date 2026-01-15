package com.atguigu.xcplus2.model.entity.media;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 *
 * @TableName media_process_history
 */
@TableName(value = "media_process_history")
@Data
public class MediaProcessHistory implements Serializable {
    /**
     *
     */
    @TableId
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
     * 存储源
     */
    private String bucket;

    /**
     * 状态, 1:待处理, 4:处理中, 2:处理成功, 3:处理失败
     * 对应MediaProcessStatus枚举：
     * - PENDING(1): 待处理（历史记录中通常不会有此状态）
     * - PROCESSING(4): 处理中（历史记录中通常不会有此状态）
     * - SUCCESS(2): 处理成功，任务正常完成
     * - FAILED(3): 处理失败，任务执行失败
     * 注意：历史记录中主要是SUCCESS和FAILED状态
     */
    private String status;

    /**
     * 上传时间 - 插入时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createDate;

    /**
     * 完成时间 - 插入和更新时自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date finishDate;

    /**
     * 媒资文件访问地址
     */
    private String url;

    /**
     * 文件路径
     */
    private String filePath;

    /**
     * 失败原因
     */
    private String errormsg;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}