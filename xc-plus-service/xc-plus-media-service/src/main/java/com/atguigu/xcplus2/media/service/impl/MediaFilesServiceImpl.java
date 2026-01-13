package com.atguigu.xcplus2.media.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.common.exception.ResultCodeEnum;
import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.common.result.CommonResponse;
import com.atguigu.xcplus2.media.mapper.MediaFilesMapper;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.media.util.StorageUtils;
import com.atguigu.xcplus2.model.dto.media.FileUploadDto;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.vo.media.FileUploadResultVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.minio.*;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Response;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static com.atguigu.xcplus2.media.util.StorageUtils.*;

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

    @Value("${minio.bucket.videofiles}")
    private String bucketVideos;

    @Value("${videoprocess.ffmpegpath}")
    private String ffmpegPath;

    @Value("${media.merge.semaphore:3}")
    private int mergeSemaphore;
    private java.util.concurrent.Semaphore MERGE_SEM;

    @Value("${media.retry.max:5}")
    private int retryMax;

    @Value("${media.retry.initialDelayMs:1000}")
    private long retryInitialDelayMs;

    @Value("${media.retry.maxDelayMs:15000}")
    private long retryMaxDelayMs;

    @javax.annotation.PostConstruct
    private void initSem() {
        MERGE_SEM = new java.util.concurrent.Semaphore(mergeSemaphore);
    }

    /**
     * 分页查询媒资文件
     * 步骤：
     * 1）构建 LambdaQueryWrapper，限定 companyId
     * 2）按 filename、fileType、auditStatus 组装筛选条件
     * 3）根据 sortBy、sortOrder 组装排序（filename/createDate × asc/desc），默认 createDate desc
     * 4）执行分页查询并封装 PageResult 返回
     */
    @Override
    public PageResult<MediaFiles> queryMediaFilesByPage(Long companyId, PageParams pageParams, MediaQueryParams mediaQueryParams) {
        LambdaQueryWrapper<MediaFiles> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(MediaFiles::getCompanyId, companyId);

        if (mediaQueryParams != null) {
            String filename = mediaQueryParams.getFilename();
            String fileType = mediaQueryParams.getFileType();
            String auditStatus = mediaQueryParams.getAuditStatus();
            queryWrapper.like(StrUtil.isNotBlank(filename), MediaFiles::getFilename, filename);
            queryWrapper.eq(StrUtil.isNotBlank(fileType), MediaFiles::getFileType, fileType);
            queryWrapper.eq(StrUtil.isNotBlank(auditStatus), MediaFiles::getAuditStatus, auditStatus);
            String sortBy = mediaQueryParams.getSortBy();
            String sortOrder = mediaQueryParams.getSortOrder();
            if (StrUtil.isNotBlank(sortBy) && StrUtil.isNotBlank(sortOrder)) {
                boolean asc = "asc".equalsIgnoreCase(sortOrder);
                if ("filename".equalsIgnoreCase(sortBy)) {
                    if (asc) queryWrapper.orderByAsc(MediaFiles::getFilename);
                    else queryWrapper.orderByDesc(MediaFiles::getFilename);
                } else if ("createDate".equalsIgnoreCase(sortBy)) {
                    if (asc) queryWrapper.orderByAsc(MediaFiles::getCreateDate);
                    else queryWrapper.orderByDesc(MediaFiles::getCreateDate);
                }
            } else {
                queryWrapper.orderByDesc(MediaFiles::getCreateDate);
            }
        }

        Long pageNo = pageParams.getPageNo();
        Long pageSize = pageParams.getPageSize();
        Page<MediaFiles> page = new Page<>(pageNo, pageSize);
        Page<MediaFiles> pageResult = baseMapper.selectPage(page, queryWrapper);
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageNo, pageSize);
    }

    /**
     * 基础直传（非视频）入口
     * 步骤：
     * 1）校验入参：bytes 非空、filename 非空
     * 2）推断 fileType（三分支）：优先 contentType，其次扩展名兜底
     * 3）计算 md5 作为 fileId，并先查库去重，命中则直接返回旧记录
     * 4）构建对象名：年/月/日/md5.ext（仅非视频允许直传）
     * 5）若判定为视频（001002）则拒绝直传，提示走分片上传四接口
     * 6）写入 MinIO（files 桶），使用带重试的 put
     * 7）通过代理对象落库（确保事务），写入 url/filePath/bucket 等
     * 8）封装并返回 FileUploadResultVo
     */
    @Override
    public FileUploadResultVo uploadFile(Long companyId, FileUploadDto uploadDto, byte[] bytes, String folder, String objectName) {
        log.info("开始上传文件，companyId={}, filename={}, contentType={}, size={}", companyId, uploadDto.getFilename(), uploadDto.getContentType(), uploadDto.getFileSize());
        if (bytes == null || bytes.length == 0) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "上传文件内容为空");
        }
        String filename = uploadDto.getFilename();
        if (StrUtil.isBlank(filename)) {
            throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "文件名称不能为空");
        }
        // 2）ffprobe 前置判定：若为视频，拒绝直传，要求走分片上传
        boolean isVideo = false;
        try {
            Path tmp = Files.createTempFile("upload_probe_", ".bin");
            Files.write(tmp, bytes);
            isVideo = ffprobeIsVideo(tmp.toAbsolutePath().toString());
            try {
                Files.deleteIfExists(tmp);
            } catch (Exception ignore) {
            }
            if (isVideo) {
                log.info("ffprobe 判定为视频，拒绝直传");
            }
        } catch (Exception e) {
            log.warn("视频判定失败，ffprobe 执行异常，err={}", e.toString());
        }
        if (!isVideo) {
            String lowerName = filename.toLowerCase();
            String ct = uploadDto.getContentType();
            boolean byExt = lowerName.endsWith(".mp4") || lowerName.endsWith(".avi") || lowerName.endsWith(".mov") || lowerName.endsWith(".mkv") || lowerName.endsWith(".flv");
            boolean byCt = StrUtil.isNotBlank(ct) && ct.startsWith("video/");
            isVideo = byExt || byCt;
            if (isVideo) {
                log.info("扩展名/Content-Type 判定为视频，拒绝直传");
            }
        }
        if (isVideo) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "视频文件必须使用分片上传接口");
        }
        // 2) 生成文件唯一标识（md5），先检查数据库去重
        String fileId = DigestUtil.md5Hex(bytes);
        MediaFiles existed = this.getById(fileId);
        if (existed != null) {
            boolean objectExists = false;
            try {
                StatObjectResponse stat = statWithRetry(StatObjectArgs.builder().bucket(existed.getBucket()).object(existed.getFilePath()).build());
                objectExists = stat != null;
            } catch (Exception e) {
                log.warn("对象检查失败，err={}", e.toString());
            }
            if (objectExists) {
                FileUploadResultVo vo = new FileUploadResultVo();
                BeanUtils.copyProperties(existed, vo);
                log.info("检测到重复文件且对象仍存在，直接返回，fileId={}, url={}", existed.getId(), existed.getUrl());
                return vo;
            } else {
                log.info("检测到重复文件但对象缺失，将重新上传并更新数据库，fileId={}", existed.getId());
            }
        }
        // 2.1）非视频：构建对象名 年/月/日/md5.ext（若无扩展名则依据文件头补齐）
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf(".")) : "";
        if (StrUtil.isBlank(ext)) {
            String ctByBytes = StorageUtils.detectContentTypeByBytes(bytes);
            String chooseExt = StorageUtils.chooseExtByContentType(ctByBytes);
            ext = StrUtil.isBlank(chooseExt) ? "" : chooseExt;
        }
        String dateFolder = getDateFolder(new Date(), true, true, true);
        objectName = dateFolder + fileId + ext;

        // 3) 上传到 MinIO：图片/文档进入 files 桶
        String chosenBucket = bucketFiles;
        log.info("开始写入MinIO，bucket={}, objectName={}", chosenBucket, objectName);
        addMediaFilesToMinIO(bytes, chosenBucket, objectName);
        // 4) 通过代理对象写入数据库（确保事务），文件类型以服务端检测为准
        String detectedContentType = detectContentType(objectName);
        String nonVideoType = detectedContentType.startsWith("image/")
                ? "001001" : "001003";
        uploadDto.setFileType(nonVideoType);
        uploadDto.setContentType(detectedContentType);
        uploadDto.setFileSize((long) (bytes == null ? 0 : bytes.length));
        MediaFiles mediaFiles = currentProxy.addMediaFilesToDb(companyId, fileId, uploadDto, chosenBucket, objectName);
        // 5) 组装并返回上传结果
        FileUploadResultVo vo = new FileUploadResultVo();
        BeanUtils.copyProperties(mediaFiles, vo);
        log.info("上传成功，fileId={}, url={}", mediaFiles.getId(), mediaFiles.getUrl());
        return vo;
    }

    /**
     * 写入 MinIO（带重试）
     * 步骤：
     * 1）校验 bytes 非空
     * 2）根据对象名推断 contentType
     * 3）构造 PutObjectArgs
     * 4）通过 putWithRetry 执行上传（指数退避处理 SlowDown）
     * 5）记录成功日志；异常抛 INTERNAL_SERVER_ERROR
     */
    @Override
    public void addMediaFilesToMinIO(byte[] bytes, String bucket, String objectName) {
        log.info("写入MinIO开始，bucket={}, objectName={}, bytes={}", bucket, objectName, (bytes == null ? 0 : bytes.length));
        try {
            if (bytes == null || bytes.length == 0) {
                throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "上传文件内容为空");
            }
            // 不再自动检查或创建桶，避免非法桶名造成资源消耗
            ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            String contentType = com.atguigu.xcplus2.media.util.StorageUtils.detectContentType(objectName);
            if ("application/octet-stream".equals(contentType)) {
                contentType = detectContentTypeByBytes(bytes);
            }
            // 3) 构造 PutObjectArgs
            PutObjectArgs args = PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(input, input.available(), -1)
                    .contentType(contentType)
                    .build();
            // 4) 通过 putWithRetry 执行上传（指数退避处理 SlowDown）
            putWithRetry(args);
            // 5) 记录成功日志
            log.info("写入MinIO成功，bucket={}, objectName={}", bucket, objectName);
        } catch (Exception e) {
            // 6) 异常抛 INTERNAL_SERVER_ERROR
            log.error("MinIO上传失败，bucket={}, objectName={}, err={}", bucket, objectName, e.toString());
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, "文件上传失败");
        }
    }

    /**
     * 媒体文件信息落库（带事务）
     * 步骤：
     * 1）按 md5 查库是否已有记录
     * 2）不存在时构造 MediaFiles 并写入 bucket/url/filePath/companyId 等
     * 3）插入记录并校验插入结果，异常抛 DATABASE_ERROR
     * 4）返回最终的 MediaFiles
     */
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
            // 记录已存在但可能对象缺失或路径变化，执行更新
            mediaFiles.setBucket(bucket);
            mediaFiles.setUrl("/" + bucket + "/" + objectName);
            mediaFiles.setFilePath(objectName);
            mediaFiles.setStatus("1");
            mediaFiles.setFileSize(uploadDto.getFileSize());
            mediaFiles.setUsername("system");
            int updated = baseMapper.updateById(mediaFiles);
            if (updated <= 0) {
                throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "更新文件信息失败");
            }
            log.info("数据库记录已更新，fileId={}, url={}", mediaFiles.getId(), mediaFiles.getUrl());
        }
        return mediaFiles;
    }

    //region 分片上传服务

    /**
     * 检查最终文件是否存在（DB + MinIO）
     * 步骤：
     * 1）按 md5 查库获取 bucket/filePath
     * 2）使用 statObject 检查对象存在性（避免读取内容）
     * 3）两者都存在返回 true，否则返回 false
     */
    @Override
    public CommonResponse<Boolean> checkFile(String fileMd5) {
        log.info("检查文件存在性，fileMd5={}", fileMd5);
        // 1）按 md5 查库获取 bucket/filePath
        MediaFiles mediaFiles = this.getById(fileMd5);
        if (mediaFiles != null) {
            String bucket = mediaFiles.getBucket();
            String filePath = mediaFiles.getFilePath();
            try {
                // 2）使用 statObject 检查对象存在性（避免读取内容）
                StatObjectArgs args = StatObjectArgs.builder().bucket(bucket).object(filePath).build();
                StatObjectResponse stat = statWithRetry(args);
                if (stat != null) {
                    // 3）两者都存在返回 true
                    log.info("文件已存在于MinIO与数据库，fileMd5={}, bucket={}, filePath={}", fileMd5, bucket, filePath);
                    return CommonResponse.success(true);
                }
            } catch (Exception e) {
                log.warn("MinIO查询失败或文件不存在，bucket={}, filePath={}, err={}", bucket, filePath, e.toString());
            }
        }
        // 4）否则返回 false
        log.info("文件不存在，fileMd5={}", fileMd5);
        return CommonResponse.success(false);
    }

    /**
     * 检查分片是否存在（MinIO）
     * 步骤：
     * 1）根据 md5 计算分片前缀 a/b/
     * 2）statObject 检查指定 chunk 是否存在
     * 3）存在返回 true，不存在返回 false
     */
    @Override
    public CommonResponse<Boolean> checkChunk(String fileMd5, int chunk) {
        // 1）根据 md5 计算分片前缀 a/b/
        String prefix = fileMd5.charAt(0) + "/" + fileMd5.charAt(1) + "/";
        String objectName = prefix + chunk;
        String bucket = bucketVideos;
        log.info("检查分片存在性，bucket={}, objectName={}", bucket, objectName);
        try {
            // 2）statObject 检查指定 chunk 是否存在
            StatObjectResponse stat = statWithRetry(StatObjectArgs.builder().bucket(bucket).object(objectName).build());
            // 3）存在返回 true，不存在返回 false
            if (stat != null) return CommonResponse.success(true);
        } catch (Exception e) {
            log.info("分片不存在，bucket={}, objectName={}, err={}", bucket, objectName, e.toString());
        }
        return CommonResponse.success(false);
    }

    /**
     * 上传分片
     * 步骤：
     * 1）校验 bytes 非空
     * 2）构造 PutObjectArgs（contentType 优先前端传入，其次按对象名推断）
     * 3）通过 putWithRetry 上传（指数退避处理 SlowDown）
     * 4）成功返回 true；失败抛 INTERNAL_SERVER_ERROR
     */
    @Override
    public CommonResponse<Boolean> uploadChunk(String fileMd5, int chunk, byte[] bytes, String contentType) {
        String prefix = fileMd5.charAt(0) + "/" + fileMd5.charAt(1) + "/";
        String objectName = prefix + chunk;
        String bucket = bucketVideos;
        log.info("上传分片开始，bucket={}, objectName={}, size={}", bucket, objectName, (bytes == null ? 0 : bytes.length));
        try {
            if (bytes == null || bytes.length == 0) {
                throw new MyBusinessException(ResultCodeEnum.PARAM_VALIDATION_FAILED, "分片内容为空");
            }
            // 构造 PutObjectArgs
            ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            PutObjectArgs args = PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(input, input.available(), -1)
                    .contentType(StrUtil.isBlank(contentType) ? detectContentType(objectName) : contentType)
                    .build();
            // 通过 putWithRetry 上传（指数退避处理 SlowDown）
            putWithRetry(args);
            log.info("上传分片成功，bucket={}, objectName={}", bucket, objectName);
            return CommonResponse.success(true);
        } catch (Exception e) {
            log.error("上传分片失败，bucket={}, objectName={}", bucket, objectName, e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, "分片上传失败");
        }
    }

    /**
     * 合并分片生成最终对象
     * 步骤：
     * 1）并发控制：Semaphore 限制并行合并数量
     * 2）判定类型：mimetype 或扩展名（视频默认 mp4）
     * 3）检查分片大小：除末片外 <5MiB 则切换为流式合并；否则服务端 Compose
     * 4）清理所有分片对象
     * 5）内容型判定兜底：ffprobe 判视频；若桶/路径不一致则迁移到正确桶并修正后缀
     * 6）落库：写入最终文件记录；返回 FileUploadResultVo
     */
    @Override
    public CommonResponse<FileUploadResultVo> mergeChunks(Long companyId, String fileMd5, String fileName, int chunkTotal, String mimetype, String fileExt) {
        try {
            MERGE_SEM.acquire();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
        String prefix = fileMd5.charAt(0) + "/" + fileMd5.charAt(1) + "/";
        String ext = StrUtil.isNotBlank(fileExt) ? fileExt.toLowerCase() : "";
        if (StrUtil.isBlank(ext) && StrUtil.isNotBlank(fileName)) {
            int dot = fileName.lastIndexOf('.');
            if (dot >= 0 && dot < fileName.length() - 1) {
                ext = fileName.substring(dot + 1).toLowerCase();
            }
        }
        boolean isVideo = (StrUtil.isNotBlank(mimetype) && mimetype.startsWith("video/"))
                || (StrUtil.isNotBlank(ext) && (ext.equals("mp4") || ext.equals("avi") || ext.equals("mov") || ext.equals("mkv") || ext.equals("flv")));
        if (isVideo && StrUtil.isBlank(ext)) {
            ext = "mp4";
        }
        String finalObject = isVideo
                ? (prefix + fileMd5 + (StrUtil.isNotBlank(ext) ? ("." + ext) : ""))
                : (getDateFolder(new Date(), true, true, true) + fileMd5 + (StrUtil.isNotBlank(ext) ? ("." + ext) : ""));
        String finalBucket = isVideo ? bucketVideos : bucketFiles;
        log.info("开始合并分片，bucket={}, finalObject={}, chunkTotal={}", finalBucket, finalObject, chunkTotal);
        try {
            // 检查分片大小，除最后一片外必须 >= 5MiB，否则走流式合并兜底
            boolean needStreamMerge = false;
            long minPartSize = 5L * 1024 * 1024;
            for (int i = 0; i < chunkTotal; i++) {
                String part = prefix + i;
                try {
                    StatObjectResponse stat = statWithRetry(
                            StatObjectArgs.builder().bucket(bucketVideos).object(part).build()
                    );
                    long size = stat.size();
                    if (i < chunkTotal - 1 && size < minPartSize) {
                        needStreamMerge = true;
                        break;
                    }
                } catch (Exception e) {
                    // 分片不存在直接失败
                    log.error("分片不存在或获取大小失败，bucket={}, object={}, err={}", bucketVideos, part, e.toString());
                    throw new MyBusinessException(ResultCodeEnum.DATA_NOT_FOUND, "分片缺失，无法合并");
                }
                // 微延迟，缓和服务端压力
                try {
                    Thread.sleep(25);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
            if (!needStreamMerge) {
                // 使用服务端合并
                List<ComposeSource> sources = new ArrayList<>();
                for (int i = 0; i < chunkTotal; i++) {
                    String part = prefix + i;
                    sources.add(ComposeSource.builder().bucket(bucketVideos).object(part).build());
                }
                ComposeObjectArgs args = ComposeObjectArgs.builder()
                        .bucket(finalBucket)
                        .object(finalObject)
                        .sources(sources)
                        .build();
                composeWithRetry(args);
                log.info("合并分片成功（服务端合并），bucket={}, object={}", finalBucket, finalObject);
            } else {
                // 走流式合并兜底，兼容小分片
                List<FilterInputStream> streams = new ArrayList<>();
                for (int i = 0; i < chunkTotal; i++) {
                    String part = prefix + i;
                    FilterInputStream is = getWithRetry(
                            GetObjectArgs.builder().bucket(bucketVideos).object(part).build()
                    );
                    streams.add(is);
                    try {
                        Thread.sleep(15);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
                // 顺序拼接输入流
                java.io.InputStream seq = new java.io.SequenceInputStream(java.util.Collections.enumeration(streams));
                try {
                    PutObjectArgs put = PutObjectArgs.builder()
                            .bucket(finalBucket)
                            .object(finalObject)
                            .stream(seq, -1, 10 * 1024 * 1024) // 未知长度，设定partSize>=5MiB
                            .contentType(StrUtil.isNotBlank(mimetype) ? mimetype : detectContentType(finalObject))
                            .build();
                    putWithRetry(put);
                    log.info("合并分片成功（流式合并），bucket={}, object={}", finalBucket, finalObject);
                } finally {
                    // 关闭所有流
                    for (FilterInputStream is : streams) {
                        try {
                            is.close();
                        } catch (Exception ignore) {
                        }
                    }
                    try {
                        seq.close();
                    } catch (Exception ignore) {
                    }
                }
            }
            // 合并成功后清理所有分片
            for (int i = 0; i < chunkTotal; i++) {
                String part = prefix + i;
                try {
                    removeWithRetry(RemoveObjectArgs.builder().bucket(bucketVideos).object(part).build());
                    log.info("删除分片成功，bucket={}, object={}", bucketVideos, part);
                } catch (Exception ex) {
                    log.warn("删除分片失败（忽略），bucket={}, object={}, err={}", bucketVideos, part, ex.toString());
                }
            }
            // 基于内容的类型判定与路径/桶更正
            boolean probeVideo = false;
            String presignedUrl = null;
            try {
                presignedUrl = minioClient.getPresignedObjectUrl(
                        GetPresignedObjectUrlArgs.builder().method(Method.GET).bucket(finalBucket).object(finalObject).build()
                );
                probeVideo = ffprobeIsVideo(presignedUrl);
            } catch (Exception e) {
                log.warn("ffprobe判定失败，url或执行异常，err={}", e.toString());
            }
            if (probeVideo) {
                if (!finalBucket.equals(bucketVideos)) {
                    String correctedObject = prefix + fileMd5 + (StrUtil.isNotBlank(ext) ? ("." + ext) : ".mp4");
                    moveObject(finalBucket, finalObject, bucketVideos, correctedObject);
                    finalBucket = bucketVideos;
                    finalObject = correctedObject;
                    log.info("更正为视频类型并迁移到视频桶，object={}", finalObject);
                }
            } else {
                if (!finalBucket.equals(bucketFiles)) {
                    String correctedObject = getDateFolder(new Date(), true, true, true) + fileMd5 + (StrUtil.isNotBlank(ext) ? ("." + ext) : "");
                    moveObject(finalBucket, finalObject, bucketFiles, correctedObject);
                    finalBucket = bucketFiles;
                    finalObject = correctedObject;
                    log.info("更正为非视频类型并迁移到文件桶，object={}", finalObject);
                }
            }
        } catch (Exception e) {
            log.error("合并分片失败，bucket={}, object={}", finalBucket, finalObject, e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, "合并分片失败");
        } finally {
            MERGE_SEM.release();
        }
        FileUploadDto dto = new FileUploadDto();
        dto.setFilename(fileName);
        dto.setContentType(mimetype);
        boolean finalIsVideo = false;
        try {
            String url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder().method(Method.GET).bucket(finalBucket).object(finalObject).build()
            );
            finalIsVideo = ffprobeIsVideo(url);
        } catch (Exception e) {
            finalIsVideo = isVideo;
        }
        dto.setFileType(finalIsVideo ? "001002" : "001003");
        try {
            StatObjectResponse finalStat = minioClient.statObject(StatObjectArgs.builder().bucket(finalBucket).object(finalObject).build());
            dto.setFileSize(finalStat != null ? finalStat.size() : 0L);
        } catch (Exception e) {
            dto.setFileSize(0L);
        }
        FileUploadResultVo vo = null;
        try {
            MediaFiles media = currentProxy.addMediaFilesToDb(companyId, fileMd5, dto, finalBucket, finalObject);
            vo = new FileUploadResultVo();
            BeanUtils.copyProperties(media, vo);
        } catch (MyBusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new MyBusinessException(ResultCodeEnum.DATABASE_ERROR, "保存合并后文件记录失败");
        }
        return CommonResponse.success(vo);
    }
    //endregion

    /**
     * 判定是否可重试（SlowDown/503 或常见网络异常）
     * 步骤：
     * 1）处理 ErrorResponseException（S3 SlowDown 或 HTTP 503）
     * 2）处理 SocketTimeout/Connect/UnknownHost/InterruptedIO 等网络异常
     */
    private boolean isRetryable(Throwable e) {
        if (e instanceof ErrorResponseException) {
            ErrorResponseException ere = (ErrorResponseException) e;
            String code = ere.errorResponse().code();
            int http = -1;
            Response resp = ere.response();
            if (resp != null) {
                try (Response r = resp) {
                    http = r.code();
                } catch (Exception ignore) {
                }
            }
            return "SlowDown".equalsIgnoreCase(code) || http == 503;
        }
        return (e instanceof java.net.ConnectException)
                || (e instanceof java.net.UnknownHostException)
                || (e instanceof java.io.InterruptedIOException);
    }

    private <T> T retry(java.util.concurrent.Callable<T> task) throws Exception {
        int max = retryMax;
        long wait = retryInitialDelayMs;
        for (int i = 0; i < max; i++) {
            try {
                return task.call();
            } catch (Exception e) {
                if (!isRetryable(e) || i == max - 1) throw e;
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
                wait = Math.min(wait * 2, retryMaxDelayMs);
            }
        }
        return null;
    }

    /**
     * 带重试的 statObject
     */
    private StatObjectResponse statWithRetry(StatObjectArgs args) throws Exception {
        return retry(() -> minioClient.statObject(args));
    }

    /**
     * 带重试的 getObject
     */
    private FilterInputStream getWithRetry(GetObjectArgs args) throws Exception {
        return retry(() -> minioClient.getObject(args));
    }

    /**
     * 带重试的 composeObject
     */
    private void composeWithRetry(ComposeObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.composeObject(args);
            return null;
        });
    }

    /**
     * 带重试的 putObject
     */
    private void putWithRetry(PutObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.putObject(args);
            return null;
        });
    }

    /**
     * 带重试的 copyObject
     */
    private void copyWithRetry(CopyObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.copyObject(args);
            return null;
        });
    }

    /**
     * 带重试的 removeObject
     */
    private void removeWithRetry(RemoveObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.removeObject(args);
            return null;
        });
    }

    /**
     * 迁移对象（源桶→目标桶）
     * 步骤：
     * 1）copyWithRetry 执行复制
     * 2）removeWithRetry 删除源对象（异常忽略）
     */
    private void moveObject(String srcBucket, String srcObject, String dstBucket, String dstObject) throws Exception {
        copyWithRetry(CopyObjectArgs.builder()
                .bucket(dstBucket)
                .object(dstObject)
                .source(CopySource.builder().bucket(srcBucket).object(srcObject).build())
                .build());
        try {
            removeWithRetry(RemoveObjectArgs.builder().bucket(srcBucket).object(srcObject).build());
        } catch (Exception ignore) {
        }
    }

    /**
     * 使用 ffprobe 判定对象是否为视频
     * 步骤：
     * 1）定位 ffprobe 可执行路径（ffmpegPath 同目录）
     * 2）执行 ffprobe 读取流信息，判断是否存在 video 流
     * 3）返回布尔结果；异常时返回 false
     */
    private boolean ffprobeIsVideo(String url) {
        String probe = ffmpegPath;
        if (StrUtil.isNotBlank(probe) && probe.toLowerCase().endsWith("ffmpeg.exe")) {
            probe = probe.substring(0, probe.length() - "ffmpeg.exe".length()) + "ffprobe.exe";
        } else if (StrUtil.isNotBlank(probe) && probe.toLowerCase().endsWith("ffmpeg")) {
            probe = probe.substring(0, probe.length() - "ffmpeg".length()) + "ffprobe";
        } else if (StrUtil.isBlank(probe)) {
            probe = "ffprobe";
        }
        try {
            ProcessBuilder pb = new ProcessBuilder(probe, "-v", "error",
                    "-show_entries", "format=format_name,duration:stream=codec_type,codec_name,nb_frames",
                    "-of", "default=nw=1", url);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            boolean hasVideoStream = false;
            String codecName = null;
            String formatName = null;
            long nbFrames = 0;
            double duration = 0.0;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("codec_type=")) {
                    String v = line.substring("codec_type=".length()).trim();
                    if ("video".equalsIgnoreCase(v)) hasVideoStream = true;
                } else if (line.startsWith("codec_name=")) {
                    codecName = line.substring("codec_name=".length()).trim().toLowerCase();
                } else if (line.startsWith("format_name=")) {
                    formatName = line.substring("format_name=".length()).trim().toLowerCase();
                } else if (line.startsWith("nb_frames=")) {
                    String v = line.substring("nb_frames=".length()).trim();
                    try {
                        nbFrames = Long.parseLong(v);
                    } catch (Exception ignore) {
                    }
                } else if (line.startsWith("duration=")) {
                    String v = line.substring("duration=".length()).trim();
                    try {
                        duration = Double.parseDouble(v);
                    } catch (Exception ignore) {
                    }
                }
            }
            p.waitFor();
            boolean imageCodec = "png".equals(codecName) || "mjpeg".equals(codecName) || "gif".equals(codecName) || "webp".equals(codecName);
            boolean imageFormat = formatName != null && (formatName.contains("image") || formatName.contains("png") || formatName.contains("jpeg") || formatName.contains("gif") || formatName.contains("webp"));
            boolean hasDuration = duration > 0.5;
            boolean hasMultiFrames = nbFrames > 1;
            return hasVideoStream && !imageCodec && !imageFormat && (hasDuration || hasMultiFrames);
        } catch (Exception e) {
            return false;
        }
    }

    // detectContentType 与 getDateFolder 已抽到 StorageUtils
}
