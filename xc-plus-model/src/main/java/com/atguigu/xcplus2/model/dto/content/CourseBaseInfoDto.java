package com.atguigu.xcplus2.model.dto.content;

import com.atguigu.xcplus2.model.entity.content.CourseBase;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 课程基本信息DTO（包含课程基本信息+营销信息）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel(value = "CourseBaseInfoDto", description = "课程详细信息")
public class CourseBaseInfoDto extends CourseBase {

    @ApiModelProperty(value = "收费规则，对应数据字典")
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

    @ApiModelProperty(value = "大分类名称")
    private String mtName;

    @ApiModelProperty(value = "小分类名称")
    private String stName;
}
