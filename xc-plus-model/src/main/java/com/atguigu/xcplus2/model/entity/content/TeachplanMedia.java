package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 *
 * @TableName teachplan_media
 */
@TableName(value = "teachplan_media")
@Data
public class TeachplanMedia implements Serializable {
    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    /**
     * 媒资文件id
     */
    private String mediaId;
    /**
     * 课程计划标识
     */
    private Long teachplanId;
    /**
     * 课程标识
     */
    private Long courseId;
    /**
     * 媒资文件原始名称
     */
    private String mediaFilename;
    /**
     *
     */
    private LocalDateTime createDate;
    /**
     * 创建人
     */
    private String createPeople;
    /**
     * 修改人
     */
    private String changePeople;
}