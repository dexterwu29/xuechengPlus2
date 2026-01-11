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

    @Resource
    private MediaFilesService currentProxy;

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

    @Override
    public FileUploadResultVo uploadFile(Long companyId, FileUploadDto uploadDto, byte[] bytes, String folder, String objectName) {
        log.info("开始上传文件，companyId={}, filename={}, contentType={}, size={}", companyId, uploadDto.getFilename(), uploadDto.getContentType(), uploadDto.getFileSize());
        // 1) 基础参数校验（文件内容、文件名）
        if (bytes == null || bytes.length == 0) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "上传文件内容为空");
        }
        String filename = uploadDto.getFilename();
        if (StrUtil.isBlank(filename)) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "文件名称不能为空");
        }
        // fileType 三分支映射（图片/视频/其它），优先依据 contentType，其次扩展名兜底
        String ct = uploadDto.getContentType();
        if (StrUtil.isNotBlank(ct) && ct.startsWith("image/")) {
            uploadDto.setFileType("001001");
        } else if (StrUtil.isNotBlank(ct) && ct.startsWith("video/")) {
            uploadDto.setFileType("001002");
        } else {
            String lower = filename.toLowerCase();
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".gif") || lower.endsWith(".bmp") || lower.endsWith(".webp")) {
                uploadDto.setFileType("001001");
            } else if (lower.endsWith(".mp4") || lower.endsWith(".avi") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".flv")) {
                uploadDto.setFileType("001002");
            } else {
                uploadDto.setFileType("001003");
            }
        }
        // 2) 生成文件唯一标识（md5），先检查数据库去重
        String fileId = DigestUtil.md5Hex(bytes);
        MediaFiles existed = this.getById(fileId);
        if (existed != null) {
            FileUploadResultVo vo = new FileUploadResultVo();
            // 使用旧数据
            BeanUtils.copyProperties(existed, vo);
            log.info("检测到重复文件，跳过命名、上传与落表，fileId={}, url={}", existed.getId(), existed.getUrl());
            return vo;
        }
        // 2.1) 处理对象名与目录（仅在非重复时执行）
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf(".")) : "";
        if (StrUtil.isBlank(objectName)) {
            objectName = fileId + ext;
        }
        if (StrUtil.isBlank(folder)) {
            folder = getDateFolder(new Date(), true, true, true);
        } else if (!folder.endsWith("/")) {
            folder = folder + "/";
        }
        objectName = folder + objectName;

        // 3) 上传到 MinIO
        addMediaFilesToMinIO(bytes, bucketFiles, objectName);
        // 4) 通过代理对象写入数据库（确保事务）
        MediaFiles mediaFiles = currentProxy.addMediaFilesToDb(companyId, fileId, uploadDto, bucketFiles, objectName);
        // 5) 组装并返回上传结果
        FileUploadResultVo vo = new FileUploadResultVo();
        BeanUtils.copyProperties(mediaFiles, vo);
        log.info("上传成功，fileId={}, url={}", mediaFiles.getId(), mediaFiles.getUrl());
        return vo;
    }

    @Override
    public void addMediaFilesToMinIO(byte[] bytes, String bucket, String objectName) {
        log.info("写入MinIO开始，bucket={}, objectName={}, bytes={}", bucket, objectName, (bytes == null ? 0 : bytes.length));
        try {
            ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            String contentType = detectContentType(objectName);
            PutObjectArgs args = PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(input, input.available(), -1)
                    .contentType(contentType)
                    .build();
            minioClient.putObject(args);
            log.info("写入MinIO成功，bucket={}, objectName={}", bucket, objectName);
        } catch (Exception e) {
            log.error("MinIO上传失败，bucket={}, objectName={}", bucket, objectName, e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, "文件上传失败");
        }
    }

    @Transactional
    @Override
    public MediaFiles addMediaFilesToDb(Long companyId, String fileMd5, FileUploadDto uploadDto, String bucket, String objectName) {
        log.info("写入数据库开始，companyId={}, fileMd5={}, bucket={}, objectName={}", companyId, fileMd5, bucket, objectName);
        MediaFiles mediaFiles = this.getById(fileMd5);
        if (mediaFiles == null) {
            mediaFiles = new MediaFiles();
            // 复制属性
            BeanUtils.copyProperties(uploadDto, mediaFiles);
            mediaFiles.setId(fileMd5);
            mediaFiles.setFileId(fileMd5);
            mediaFiles.setCompanyId(companyId);
            mediaFiles.setBucket(bucket);
            mediaFiles.setUrl("/" + bucket + "/" + objectName);
            mediaFiles.setFilePath(objectName);
            mediaFiles.setStatus("1");
            mediaFiles.setFileSize(uploadDto.getFileSize());
            int insert = baseMapper.insert(mediaFiles);
            // 测试回滚
            // int error = 1 / 0;
            if (insert <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "保存文件信息失败");
            }
            log.info("数据库新增成功，fileId={}, url={}", mediaFiles.getId(), mediaFiles.getUrl());
        } else {
            log.info("数据库记录已存在，fileId={}", mediaFiles.getId());
        }
        return mediaFiles;
    }

    private String detectContentType(String objectName) {
        String lower = objectName.toLowerCase();
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".bmp")) return "image/bmp";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".avi")) return "video/x-msvideo";
        if (lower.endsWith(".mov")) return "video/quicktime";
        if (lower.endsWith(".mkv")) return "video/x-matroska";
        if (lower.endsWith(".flv")) return "video/x-flv";
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".doc")) return "application/msword";
        if (lower.endsWith(".docx")) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if (lower.endsWith(".xls")) return "application/vnd.ms-excel";
        if (lower.endsWith(".xlsx")) return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        if (lower.endsWith(".ppt")) return "application/vnd.ms-powerpoint";
        if (lower.endsWith(".pptx")) return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
        if (lower.endsWith(".txt")) return "text/plain";
        return "application/octet-stream";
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
