package com.atguigu.xcplus2.model.vo.media;

import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import io.swagger.annotations.ApiModel;
import lombok.Data;

@ApiModel(value = "FileUploadResultVo", description = "上传文件的返回结果")
@Data
public class FileUploadResultVo extends MediaFiles {
    // 暂无额外的属性
}
