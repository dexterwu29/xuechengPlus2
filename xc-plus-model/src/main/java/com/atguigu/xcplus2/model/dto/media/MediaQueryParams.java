package com.atguigu.xcplus2.model.dto.media;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.ToString;

@ApiModel(value = "MediaQueryParams", description = "查询[媒资文件]的请求参数")
@Data
@ToString
public class MediaQueryParams {

    @ApiModelProperty("媒资文件名称")
    private String filename;

    @ApiModelProperty("媒资类型")
    private String fileType;

    @ApiModelProperty("审核状态")
    private String auditStatus;

    @ApiModelProperty("排序字段：filename 或 createDate")
    private String sortBy;

    @ApiModelProperty("排序方向：asc 或 desc")
    private String sortOrder;
}
