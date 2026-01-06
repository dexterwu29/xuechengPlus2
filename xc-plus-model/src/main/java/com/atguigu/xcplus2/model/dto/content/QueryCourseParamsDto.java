package com.atguigu.xcplus2.model.dto.content;

import lombok.Data;
import lombok.ToString;

/**
 * 查询课程参数
 */
@Data
@ToString
public class QueryCourseParamsDto {

    //审核状态
    private String auditStatus;
    //课程名称
    private String courseName;
    //发布状态
    private String publishStatus;

}