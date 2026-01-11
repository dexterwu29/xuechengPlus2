package com.atguigu.xcplus2.model.entity.media;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 媒资信息
 *
 * @TableName media_files
 */
@ApiModel(value = "MediaFiles", description = "媒资文件信息")
@TableName(value = "media_files")
@Data
public class MediaFiles implements Serializable {

    @ApiModelProperty("文件ID,md5值")
    @TableId
    private String id;

    @ApiModelProperty("机构ID")
    private Long companyId;

    @ApiModelProperty("机构名称")
    private String companyName;

    @ApiModelProperty("文件名称")
    private String filename;

    @ApiModelProperty("文件类型")
    private String fileType;

    @ApiModelProperty("标签")
    private String tags;

    @ApiModelProperty("存储桶名称")
    private String bucket;

    @ApiModelProperty("存储桶后路径")
    private String filePath;

    @ApiModelProperty("文件ID")
    private String fileId;

    @ApiModelProperty("媒资文件访问地址")
    private String url;

    @ApiModelProperty("上传人")
    private String username;

    @ApiModelProperty("上传时间")
    @TableField(fill = FieldFill.INSERT)
    private Date createDate;

    @ApiModelProperty("修改时间")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date changeDate;

    @ApiModelProperty("状态 1:正常，0:不展示")
    private String status;

    @ApiModelProperty("备注")
    private String remark;

    @ApiModelProperty("审核状态")
    private String auditStatus;

    @ApiModelProperty("审核意见")
    private String auditMind;

    @ApiModelProperty("文件大小")
    private Long fileSize;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;
}