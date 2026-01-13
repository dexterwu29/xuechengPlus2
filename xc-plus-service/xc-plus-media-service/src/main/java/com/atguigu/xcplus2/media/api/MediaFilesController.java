package com.atguigu.xcplus2.media.api;

import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.model.dto.media.FileUploadDto;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.vo.media.FileUploadResultVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;

@Api(tags = "媒资文件管理接口")
@RestController
public class MediaFilesController {

    @Resource
    private MediaFilesService mediaFileService;

    @ApiOperation("查询媒资文件列表by分页条件")
    @PostMapping("/files")
    public PageResult<MediaFiles> getMediaFilesPage(PageParams pageParams,
                                                    @RequestBody(required = false) MediaQueryParams mediaQueryParams) {
        Long companyId = 1232141425L;
        return mediaFileService.queryMediaFilesByPage(companyId, pageParams, mediaQueryParams);
    }

    @ApiOperation("上传文件")
    @PostMapping(value = "/upload/coursefile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FileUploadResultVo upload(@RequestPart("filedata") MultipartFile upload,
                                     @RequestParam(value = "folder", required = false) String folder,
                                     @RequestParam(value = "objectName", required = false) String objectName) {
        // 参数校验
        if (upload == null || upload.isEmpty()) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "上传文件为空");
        }
        // 封装请求参数
        Long companyId = 1232141425L;
        FileUploadDto dto = new FileUploadDto();
        dto.setFilename(upload.getOriginalFilename());
        dto.setContentType(upload.getContentType()); // 获取文件类型，由服务器二次校验
        dto.setFileSize(upload.getSize());
        try {
            // 调用service 前端传入的都不可信！
            return mediaFileService.uploadFile(companyId, dto, upload.getBytes(), folder, objectName);
        } catch (MyBusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, e.getMessage() == null ? "文件上传失败" : e.getMessage());
        }
    }
}
