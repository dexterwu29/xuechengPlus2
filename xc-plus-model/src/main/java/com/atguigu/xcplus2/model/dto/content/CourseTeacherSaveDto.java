package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.ToString;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@ApiModel(value = "CourseTeacherSaveDto", description = "保存课程教师的请求参数")
@Data
@ToString
public class CourseTeacherSaveDto {

    @ApiModelProperty(value = "记录ID，新增为空，修改必填")
    private Long id;

    @ApiModelProperty(value = "课程ID", required = true)
    @NotNull(message = "课程ID不能为空")
    private Long courseId;

    @ApiModelProperty(value = "教师姓名", required = true)
    @NotEmpty(message = "教师姓名不能为空")
    private String teacherName;

    @ApiModelProperty(value = "教师职位")
    private String position;

    @ApiModelProperty(value = "教师简介")
    private String introduction;

    @ApiModelProperty(value = "照片")
    private String photograph;
}
