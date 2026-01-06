package com.atguigu.xcplus2.model.entity.content;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 课程发布
 * @TableName course_publish
 */
@TableName(value ="course_publish")
@Data
public class CoursePublish implements Serializable {
    /**
     * 主键
     */
    @TableId
    private Long id;

    /**
     * 机构ID
     */
    private Long company_id;

    /**
     * 公司名称
     */
    private String company_name;

    /**
     * 课程名称
     */
    private String name;

    /**
     * 适用人群
     */
    private String users;

    /**
     * 标签
     */
    private String tags;

    /**
     * 创建人
     */
    private String username;

    /**
     * 大分类
     */
    private String mt;

    /**
     * 大分类名称
     */
    private String mt_name;

    /**
     * 小分类
     */
    private String st;

    /**
     * 小分类名称
     */
    private String st_name;

    /**
     * 课程等级
     */
    private String grade;

    /**
     * 教育模式
     */
    private String teachmode;

    /**
     * 课程图片
     */
    private String pic;

    /**
     * 课程介绍
     */
    private String description;

    /**
     * 课程营销信息，json格式
     */
    private String market;

    /**
     * 所有课程计划，json格式
     */
    private String teachplan;

    /**
     * 教师信息，json格式
     */
    private String teachers;

    /**
     * 发布时间
     */
    private LocalDateTime create_date;

    /**
     * 上架时间
     */
    private LocalDateTime online_date;

    /**
     * 下架时间
     */
    private LocalDateTime offline_date;

    /**
     * 发布状态
     */
    private String status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 收费规则，对应数据字典--203
     */
    private String charge;

    /**
     * 现价
     */
    private Double price;

    /**
     * 原价
     */
    private Double original_price;

    /**
     * 课程有效期天数
     */
    private Integer valid_days;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}