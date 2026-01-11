package com.atguigu.xcplus2.media.api;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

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

}
