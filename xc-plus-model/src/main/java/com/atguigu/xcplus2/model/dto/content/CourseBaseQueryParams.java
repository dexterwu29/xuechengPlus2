package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.ToString;

@ApiModel(value = "CourseBaseQueryParams", description = "查询课程的请求参数")
@Data
@ToString
public class CourseBaseQueryParams {

    @ApiModelProperty("课程名称")
    private String courseName;

    @ApiModelProperty("审核状态")
    private String auditStatus;

    @ApiModelProperty("发布状态")
    private String publishStatus;
}
