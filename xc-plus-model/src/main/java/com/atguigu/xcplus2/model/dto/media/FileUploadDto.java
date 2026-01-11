package com.atguigu.xcplus2.model.dto.media;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

@ApiModel(value = "FileUploadDto", description = "上传文件的请求参数")
@Data
public class FileUploadDto {

    @ApiModelProperty(value = "文件名称")
    private String filename;

    @ApiModelProperty(value = "文件内容类型")
    private String contentType;

    @ApiModelProperty(value = "文件类型编码（文档，音频，视频）")
    private String fileType;

    @ApiModelProperty(value = "文件大小")
    private Long fileSize;

    @ApiModelProperty(value = "标签")
    private String tags;

    @ApiModelProperty(value = "上传人")
    private String username;

    @ApiModelProperty(value = "备注")
    private String remark;
}
