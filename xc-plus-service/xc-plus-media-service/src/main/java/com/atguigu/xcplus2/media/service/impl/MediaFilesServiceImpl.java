package com.atguigu.xcplus2.media.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.media.mapper.MediaFilesMapper;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.model.dto.media.FileUploadDto;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.vo.media.FileUploadResultVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.io.ByteArrayInputStream;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * @author 15858
 * @description 针对表【media_files(媒资信息)】的数据库操作Service实现
 * @createDate 2026-01-11 16:12:22
 */
@Slf4j
@Service
public class MediaFilesServiceImpl extends ServiceImpl<MediaFilesMapper, MediaFiles>
        implements MediaFilesService {

    @Resource
    private MinioClient minioClient;

    @Value("${minio.bucket.files}")
    private String bucketFiles;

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

    @Transactional
    @Override
    public FileUploadResultVo uploadFile(Long companyId, FileUploadDto uploadDto, byte[] bytes, String folder, String objectName) {
        // 1) 基础参数校验（文件内容、文件名）
        if (bytes == null || bytes.length == 0) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "上传文件内容为空");
        }
        String filename = uploadDto.getFilename();
        if (StrUtil.isBlank(filename)) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "文件名称不能为空");
        }
        // 2) 生成文件唯一标识（md5），并处理对象名与目录
        String fileId = DigestUtil.md5Hex(bytes);
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf(".")) : "";
        if (StrUtil.isBlank(objectName)) {
            objectName = fileId + ext;
        }
        if (StrUtil.isBlank(folder)) {
            // 获取当前日期
            folder = getDateFolder(new Date(), true, true, true);
        } else if (!folder.endsWith("/")) {
            folder = folder + "/";
        }
        objectName = folder + objectName;
        // 3) 上传到 MinIO（按 files 桶，将对象流写入存储）
        try {
            ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            PutObjectArgs args = PutObjectArgs.builder()
                    .bucket(bucketFiles)
                    .object(objectName)
                    .stream(input, input.available(), -1)
                    .contentType(uploadDto.getContentType())
                    .build();
            minioClient.putObject(args);
        } catch (Exception e) {
            log.error("MinIO上传失败，bucket={}, objectName={}, filename={}", bucketFiles, objectName, filename, e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, "文件上传失败");
        }
        // 4) 数据库落表：按 md5 作为主键查询，无则新增记录
        MediaFiles mediaFiles = this.getById(fileId);
        if (mediaFiles == null) {
            mediaFiles = new MediaFiles();
            BeanUtils.copyProperties(uploadDto, mediaFiles);
            mediaFiles.setId(fileId);
            mediaFiles.setFileId(fileId);
            mediaFiles.setCompanyId(companyId);
            mediaFiles.setBucket(bucketFiles);
            mediaFiles.setUrl("/" + bucketFiles + "/" + objectName);
            mediaFiles.setFilePath(objectName);
            // mediaFiles.setCreateDate(LocalDateTime.now()); // 已经设置自动填充
            mediaFiles.setStatus("1");
            mediaFiles.setFileSize(uploadDto.getFileSize());
            int insert = baseMapper.insert(mediaFiles);
            if (insert <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "保存文件信息失败");
            }
        }
        // 5) 组装并返回上传结果
        FileUploadResultVo vo = new FileUploadResultVo();
        BeanUtils.copyProperties(mediaFiles, vo);
        return vo;
    }

    private String getDateFolder(Date date, boolean year, boolean month, boolean day) {
        // 依日期生成目录：年/月/日/
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
        String[] arr = sdf.format(date).split("-");
        StringBuilder sb = new StringBuilder();
        if (year) {
            sb.append(arr[0]).append("/");
        }
        if (month) {
            sb.append(arr[1]).append("/");
        }
        if (day) {
            sb.append(arr[2]).append("/");
        }
        return sb.toString();
    }
}



