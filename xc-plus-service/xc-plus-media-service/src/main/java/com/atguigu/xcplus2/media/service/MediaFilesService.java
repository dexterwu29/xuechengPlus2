package com.atguigu.xcplus2.media.service;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * @author 15858
 * @description 针对表【media_files(媒资信息)】的数据库操作Service
 * @createDate 2026-01-11 16:12:22
 */
public interface MediaFilesService extends IService<MediaFiles> {

    /**
     * [媒资文件]的分页查询
     *
     * @param companyId        机构id
     * @param pageParams       分页参数
     * @param mediaQueryParams 查询条件
     * @return 分页结果
     */
    PageResult<MediaFiles> queryMediaFilesByPage(Long companyId, PageParams pageParams, MediaQueryParams mediaQueryParams);
}
