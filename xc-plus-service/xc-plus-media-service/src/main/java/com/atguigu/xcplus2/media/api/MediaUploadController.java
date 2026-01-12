package com.atguigu.xcplus2.media.api;

import com.atguigu.xcplus2.common.result.CommonResponse;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.model.vo.media.FileUploadResultVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;

@Api(tags = "分片上传接口")
@RestController
public class MediaUploadController {

    @Resource
    private MediaFilesService mediaFilesService;

    //region 分片上传接口
    @ApiOperation("注册文件（检查是否存在）")
    @PostMapping(value = "/upload/checkfile", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public CommonResponse<Boolean> checkfile(@RequestParam("fileMd5") String fileMd5) {
        return mediaFilesService.checkFile(fileMd5);
    }

    @ApiOperation("检查分片是否存在")
    @PostMapping(value = "/upload/checkchunk", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public CommonResponse<Boolean> checkchunk(@RequestParam("fileMd5") String fileMd5,
                                              @RequestParam("chunk") int chunk,
                                              @RequestParam(value = "chunkSize", required = false) Integer chunkSize) {
        return mediaFilesService.checkChunk(fileMd5, chunk);
    }

    @ApiOperation("上传分片")
    @PostMapping(value = "/upload/uploadchunk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CommonResponse<Boolean> uploadchunk(@RequestPart("file") MultipartFile file,
                                               @RequestParam("fileMd5") String fileMd5,
                                               @RequestParam("chunk") int chunk) throws Exception {
        byte[] bytes = file.getBytes();
        String contentType = file.getContentType();
        return mediaFilesService.uploadChunk(fileMd5, chunk, bytes, contentType);
    }

    @ApiOperation("合并分片")
    @PostMapping(value = "/upload/mergechunks", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public CommonResponse<FileUploadResultVo> mergechunks(@RequestParam("fileMd5") String fileMd5,
                                                          @RequestParam("fileName") String fileName,
                                                          @RequestParam(value = "chunkTotal", required = false) Integer chunkTotal,
                                                          @RequestParam(value = "chunkSum", required = false) Integer chunkSum,
                                                          @RequestParam(value = "mimetype", required = false) String mimetype,
                                                          @RequestParam(value = "fileExt", required = false) String fileExt) {
        int total = (chunkTotal != null) ? chunkTotal : (chunkSum != null ? chunkSum : 0);
        Long companyId = 1232141425L;
        return mediaFilesService.mergeChunks(companyId, fileMd5, fileName, total, mimetype, fileExt);
    }
    //endregion
}

