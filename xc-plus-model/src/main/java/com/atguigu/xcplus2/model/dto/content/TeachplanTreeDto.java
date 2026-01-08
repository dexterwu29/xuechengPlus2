package com.atguigu.xcplus2.model.dto.content;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@ApiModel(value = "TeachplanTreeDto", description = "教学计划树节点")
public class TeachplanTreeDto {
    @ApiModelProperty(value = "教学计划ID")
    private Long id;
    @ApiModelProperty(value = "课程ID")
    private Long courseId;
    @ApiModelProperty(value = "课程发布ID")
    private Long cousePubId;
    @ApiModelProperty(value = "父节点ID")
    private Long parentid;
    @ApiModelProperty(value = "节点名称")
    private String pname;
    @ApiModelProperty(value = "层级：1章、2节、3小节")
    private String grade;
    @ApiModelProperty(value = "媒资类型")
    private String mediaType;
    @ApiModelProperty(value = "排序字段")
    private Integer orderby;
    @ApiModelProperty(value = "是否支持试学")
    private String isPreview;
    @ApiModelProperty(value = "开始时间")
    private LocalDateTime startTime;
    @ApiModelProperty(value = "结束时间")
    private LocalDateTime endTime;
    @ApiModelProperty(value = "创建时间")
    private LocalDateTime createDate;
    @ApiModelProperty(value = "修改时间")
    private LocalDateTime changeDate;
    @ApiModelProperty(value = "状态")
    private Integer status;
    @ApiModelProperty(value = "子节点集合")
    private List<TeachplanTreeDto> teachPlanTreeNodes;
    @ApiModelProperty(value = "叶子节点媒资信息")
    private TeachplanMediaDto teachplanMedia;
}

