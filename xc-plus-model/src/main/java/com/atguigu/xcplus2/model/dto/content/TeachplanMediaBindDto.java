package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.ToString;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@ApiModel(value = "TeachplanMediaBindDto", description = "教学计划媒资绑定请求参数")
@Data
@ToString
public class TeachplanMediaBindDto {

    @ApiModelProperty(value = "教学计划ID", required = true)
    @NotNull(message = "教学计划ID不能为空")
    private Long teachplanId;

    @ApiModelProperty(value = "媒资文件ID", required = true)
    @NotEmpty(message = "媒资文件ID不能为空")
    private String mediaId;

    @ApiModelProperty(value = "媒资文件名称", required = true)
    @NotEmpty(message = "媒资文件名称不能为空")
    private String fileName;
}