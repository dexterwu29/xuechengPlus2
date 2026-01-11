package com.atguigu.xcplus2.model.dto.content;

import com.atguigu.xcplus2.common.validation.ValidationGroups;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Null;
import javax.validation.constraints.Size;

/**
 * 保存课程DTO（新增/修改）
 */
@ApiModel(value = "CourseBaseSaveDto", description = "保存课程信息（新增或修改）的请求参数")
@Data
public class CourseBaseSaveDto {

    @ApiModelProperty(value = "课程id", required = true)
    @Null(message = "新增课程不需要指定id", groups = ValidationGroups.Insert.class)
    @NotNull(message = "修改课程必须指定id", groups = ValidationGroups.Update.class)
    private Long id;

    @ApiModelProperty(value = "课程名称", required = true)
    @NotEmpty(message = "课程名称不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String name;

    @ApiModelProperty(value = "适用人群", required = true)
    @NotEmpty(message = "适用人群不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    @Size(message = "适用人群内容过少", min = 10, groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String users;

    @ApiModelProperty(value = "课程标签")
    private String tags;

    @ApiModelProperty(value = "大分类", required = true)
    @NotEmpty(message = "课程大分类不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String mt;

    @ApiModelProperty(value = "小分类", required = true)
    @NotEmpty(message = "课程小分类不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String st;

    @ApiModelProperty(value = "课程等级", required = true)
    @NotEmpty(message = "课程等级不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String grade;

    @ApiModelProperty(value = "教学模式（common普通，record 录播，live直播等）", required = true)
    @NotEmpty(message = "教学模式不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String teachmode;

    @ApiModelProperty(value = "课程介绍")
    @Size(message = "课程介绍内容过少", min = 10, groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String description;

    @ApiModelProperty(value = "课程图片", required = true)
    private String pic;

    @ApiModelProperty(value = "收费规则，对应数据字典", required = true)
    @NotEmpty(message = "收费规则不能为空", groups = {ValidationGroups.Insert.class, ValidationGroups.Update.class})
    private String charge;

    @ApiModelProperty(value = "价格")
    private Double price;

    @ApiModelProperty(value = "原价")
    private Double originalPrice;

    @ApiModelProperty(value = "qq")
    private String qq;

    @ApiModelProperty(value = "微信")
    private String wechat;

    @ApiModelProperty(value = "电话")
    private String phone;

    @ApiModelProperty(value = "有效期")
    private Integer validDays;
}
