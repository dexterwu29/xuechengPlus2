package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 课程-教师关系表
 *
 * @TableName course_teacher
 */
@TableName(value = "course_teacher")
@Data
public class CourseTeacher implements Serializable {
    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    /**
     * 课程标识
     */
    private Long courseId;
    /**
     * 教师标识
     */
    private String teacherName;
    /**
     * 教师职位
     */
    private String position;
    /**
     * 教师简介
     */
    private String introduction;
    /**
     * 照片
     */
    private String photograph;
    /**
     * 创建时间
     */
    private LocalDateTime createDate;
}