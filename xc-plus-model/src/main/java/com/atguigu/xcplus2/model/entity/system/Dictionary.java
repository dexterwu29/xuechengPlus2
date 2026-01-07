package com.atguigu.xcplus2.model.entity.system;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

@ApiModel(description = "数据字典")
@TableName(value ="dictionary")
@Data
public class Dictionary implements Serializable {

    @ApiModelProperty("id标识")
    @TableId(type = IdType.AUTO)
    private Long id;

    @ApiModelProperty("数据字典名称")
    private String name;

    @ApiModelProperty("数据字典代码")
    private String code;

    @ApiModelProperty("数据字典项--json格式")
    private String itemValues;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}