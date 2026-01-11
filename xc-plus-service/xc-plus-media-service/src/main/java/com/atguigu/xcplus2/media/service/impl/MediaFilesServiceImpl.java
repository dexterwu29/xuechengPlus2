package com.atguigu.xcplus2.media.service.impl;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.media.mapper.MediaFilesMapper;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * @author 15858
 * @description 针对表【media_files(媒资信息)】的数据库操作Service实现
 * @createDate 2026-01-11 16:12:22
 */
@Service
public class MediaFilesServiceImpl extends ServiceImpl<MediaFilesMapper, MediaFiles>
        implements MediaFilesService {

    @Override
    public PageResult<MediaFiles> queryMediaFilesByPage(Long companyId, PageParams pageParams, MediaQueryParams mediaQueryParams) {
        // 构建查询条件
        LambdaQueryWrapper<MediaFiles> queryWrapper = new LambdaQueryWrapper<>();

        // 只查询当前机构的媒资文件
        queryWrapper.eq(MediaFiles::getCompanyId, companyId);

        if (mediaQueryParams != null) {
            String filename = mediaQueryParams.getFilename();
            String fileType = mediaQueryParams.getFileType();
            String auditStatus = mediaQueryParams.getAuditStatus();
            // 模糊查询文件名称
            queryWrapper.like(StrUtil.isNotBlank(filename), MediaFiles::getFilename, filename);
            // 文件类型
            queryWrapper.eq(StrUtil.isNotBlank(fileType), MediaFiles::getFileType, fileType);
            // 审核状态
            queryWrapper.eq(StrUtil.isNotBlank(auditStatus), MediaFiles::getAuditStatus, auditStatus);
        }

        // 分页对象
        Long pageNo = pageParams.getPageNo();
        Long pageSize = pageParams.getPageSize();
        Page<MediaFiles> page = new Page<>(pageNo, pageSize);
        // 查询
        Page<MediaFiles> pageResult = baseMapper.selectPage(page, queryWrapper);
        // 封装返回
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageNo, pageSize);
    }

}




