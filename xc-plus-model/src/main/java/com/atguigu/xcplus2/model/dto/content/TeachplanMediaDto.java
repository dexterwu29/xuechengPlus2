package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

@Data
@ApiModel(value = "TeachplanMediaDto", description = "教学计划媒资信息")
public class TeachplanMediaDto {
    @ApiModelProperty(value = "记录ID")
    private Long id;
    @ApiModelProperty(value = "教学计划ID")
    private Long teachplanId;
    @ApiModelProperty(value = "课程ID")
    private Long courseId;
    @ApiModelProperty(value = "课程发布ID")
    private Long coursePubId;
    @ApiModelProperty(value = "媒资文件ID")
    private String mediaId;
    @ApiModelProperty(value = "媒资文件名称")
    private String mediaFilename;
}

