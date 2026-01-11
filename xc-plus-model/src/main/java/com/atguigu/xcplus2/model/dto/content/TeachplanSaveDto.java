package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.ToString;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@ApiModel(value = "TeachplanSaveDto", description = "保存教学计划的请求参数")
@Data
@ToString
public class TeachplanSaveDto {

    @ApiModelProperty(value = "教学计划ID，新增为空，修改必填")
    private Long id;

    @ApiModelProperty(value = "课程计划名称", required = true)
    @NotEmpty(message = "课程计划名称不能为空")
    private String pname;

    @ApiModelProperty(value = "父节点ID，章为0，节/小节需指定父节点", required = true)
    @NotNull(message = "父节点ID不能为空")
    private Long parentid;

    @ApiModelProperty(value = "层级：1章、2节、3小节", required = true)
    @NotNull(message = "层级不能为空")
    @Min(value = 1, message = "层级最小为1")
    @Max(value = 3, message = "层级最大为3")
    private Integer grade;

    @ApiModelProperty(value = "媒资类型：1视频、2文档")
    private String mediaType;

    @ApiModelProperty(value = "课程ID", required = true)
    @NotNull(message = "课程ID不能为空")
    private Long courseId;

    @ApiModelProperty(value = "课程发布ID")
    private Long coursePubId;

    @ApiModelProperty(value = "是否试学")
    private String isPreview;
}
