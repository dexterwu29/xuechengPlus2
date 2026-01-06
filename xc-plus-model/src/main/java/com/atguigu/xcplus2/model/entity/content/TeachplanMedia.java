package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 
 * @TableName teachplan_media
 */
@TableName(value ="teachplan_media")
@Data
public class TeachplanMedia implements Serializable {
    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 媒资文件id
     */
    private String media_id;

    /**
     * 课程计划标识
     */
    private Long teachplan_id;

    /**
     * 课程标识
     */
    private Long course_id;

    /**
     * 媒资文件原始名称
     */
    private String media_fileName;

    /**
     * 
     */
    private LocalDateTime create_date;

    /**
     * 创建人
     */
    private String create_people;

    /**
     * 修改人
     */
    private String change_people;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}