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
import com.atguigu.xcplus2.model.dto.media.FileUploadDto;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.vo.media.FileUploadResultVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.minio.*;
import io.minio.http.Method;
import io.minio.errors.ErrorResponseException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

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

    private static final java.util.concurrent.Semaphore MERGE_SEM = new java.util.concurrent.Semaphore(3);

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
        // 2.1) 处理对象名与目录（仅在非重复时执行），非视频走 年/月/日/md5.ext
        String ext = filename.contains(".") ? filename.substring(filename.lastIndexOf(".")) : "";
        String dateFolder = getDateFolder(new Date(), true, true, true);
        objectName = dateFolder + fileId + ext;

        // 2.2) 视频类型必须走分片上传到 video 桶，拒绝直传，防止绕过前端污染数据源
        if ("001002".equals(uploadDto.getFileType())) {
            throw new MyBusinessException(ResultCodeEnum.OPERATION_NOT_ALLOWED, "视频文件必须使用分片上传接口：/media/upload/checkfile、/checkchunk、/uploadchunk、/mergechunks");
        }

        // 3) 上传到 MinIO：图片/文档进入 files 桶
        String chosenBucket = bucketFiles;
        log.info("开始写入MinIO，bucket={}, objectName={}", chosenBucket, objectName);
        addMediaFilesToMinIO(bytes, chosenBucket, objectName);
        // 4) 通过代理对象写入数据库（确保事务）
        MediaFiles mediaFiles = currentProxy.addMediaFilesToDb(companyId, fileId, uploadDto, chosenBucket, objectName);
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
            putWithRetry(args);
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

    //region 分片上传服务
    @Override
    public CommonResponse<Boolean> checkFile(String fileMd5) {
        log.info("检查文件存在性，fileMd5={}", fileMd5);
        MediaFiles mediaFiles = this.getById(fileMd5);
        if (mediaFiles != null) {
            String bucket = mediaFiles.getBucket();
            String filePath = mediaFiles.getFilePath();
            try {
                StatObjectArgs args = StatObjectArgs.builder().bucket(bucket).object(filePath).build();
                StatObjectResponse stat = statWithRetry(args);
                if (stat != null) {
                    log.info("文件已存在于MinIO与数据库，fileMd5={}, bucket={}, filePath={}", fileMd5, bucket, filePath);
                    return CommonResponse.success(true);
                }
            } catch (Exception e) {
                log.warn("MinIO查询失败或文件不存在，bucket={}, filePath={}, err={}", bucket, filePath, e.toString());
            }
        }
        log.info("文件不存在，fileMd5={}", fileMd5);
        return CommonResponse.success(false);
    }

    @Override
    public CommonResponse<Boolean> checkChunk(String fileMd5, int chunk) {
        String prefix = fileMd5.charAt(0) + "/" + fileMd5.charAt(1) + "/";
        String objectName = prefix + chunk;
        String bucket = bucketVideos;
        log.info("检查分片存在性，bucket={}, objectName={}", bucket, objectName);
        try {
            StatObjectResponse stat = statWithRetry(StatObjectArgs.builder().bucket(bucket).object(objectName).build());
            if (stat != null) return CommonResponse.success(true);
        } catch (Exception e) {
            log.info("分片不存在，bucket={}, objectName={}, err={}", bucket, objectName, e.toString());
        }
        return CommonResponse.success(false);
    }

    @Override
    public CommonResponse<Boolean> uploadChunk(String fileMd5, int chunk, byte[] bytes, String contentType) {
        String prefix = fileMd5.charAt(0) + "/" + fileMd5.charAt(1) + "/";
        String objectName = prefix + chunk;
        String bucket = bucketVideos;
        log.info("上传分片开始，bucket={}, objectName={}, size={}", bucket, objectName, (bytes == null ? 0 : bytes.length));
        try {
            ByteArrayInputStream input = new ByteArrayInputStream(bytes);
            PutObjectArgs args = PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(input, input.available(), -1)
                    .contentType(StrUtil.isBlank(contentType) ? detectContentType(objectName) : contentType)
                    .build();
            putWithRetry(args);
            log.info("上传分片成功，bucket={}, objectName={}", bucket, objectName);
            return CommonResponse.success(true);
        } catch (Exception e) {
            log.error("上传分片失败，bucket={}, objectName={}", bucket, objectName, e);
            throw new MyBusinessException(ResultCodeEnum.INTERNAL_SERVER_ERROR, "分片上传失败");
        }
    }

    @Override
    public CommonResponse<FileUploadResultVo> mergeChunks(Long companyId, String fileMd5, String fileName, int chunkTotal, String mimetype, String fileExt) {
        try { MERGE_SEM.acquire(); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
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
                try { Thread.sleep(25); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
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
                    try { Thread.sleep(15); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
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
                        try { is.close(); } catch (Exception ignore) {}
                    }
                    try { seq.close(); } catch (Exception ignore) {}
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
                    copyWithRetry(CopyObjectArgs.builder()
                            .bucket(bucketVideos)
                            .object(correctedObject)
                            .source(CopySource.builder().bucket(finalBucket).object(finalObject).build())
                            .build());
                    try {
                        removeWithRetry(RemoveObjectArgs.builder().bucket(finalBucket).object(finalObject).build());
                    } catch (Exception ignore) {}
                    finalBucket = bucketVideos;
                    finalObject = correctedObject;
                    log.info("更正为视频类型并迁移到视频桶，object={}", finalObject);
                }
            } else {
                if (!finalBucket.equals(bucketFiles)) {
                    String correctedObject = getDateFolder(new Date(), true, true, true) + fileMd5 + (StrUtil.isNotBlank(ext) ? ("." + ext) : "");
                    copyWithRetry(CopyObjectArgs.builder()
                            .bucket(bucketFiles)
                            .object(correctedObject)
                            .source(CopySource.builder().bucket(finalBucket).object(finalObject).build())
                            .build());
                    try {
                        removeWithRetry(RemoveObjectArgs.builder().bucket(finalBucket).object(finalObject).build());
                    } catch (Exception ignore) {}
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

    private boolean isSlowDown(Throwable e) {
        if (e instanceof ErrorResponseException) {
            ErrorResponseException ere = (ErrorResponseException) e;
            String code = ere.errorResponse().code();
            int http = ere.response() != null ? ere.response().code() : -1;
            return "SlowDown".equalsIgnoreCase(code) || http == 503;
        }
        return false;
    }

    private <T> T retry(java.util.concurrent.Callable<T> task) throws Exception {
        int max = 5;
        long wait = 1000;
        for (int i = 0; i < max; i++) {
            try {
                return task.call();
            } catch (Exception e) {
                if (!isSlowDown(e) || i == max - 1) throw e;
                try { Thread.sleep(wait); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                wait = Math.min(wait * 2, 15000);
            }
        }
        return null;
    }

    private StatObjectResponse statWithRetry(StatObjectArgs args) throws Exception {
        return retry(() -> minioClient.statObject(args));
    }

    private FilterInputStream getWithRetry(GetObjectArgs args) throws Exception {
        return retry(() -> minioClient.getObject(args));
    }

    private void composeWithRetry(ComposeObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.composeObject(args);
            return null;
        });
    }

    private void putWithRetry(PutObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.putObject(args);
            return null;
        });
    }

    private void copyWithRetry(CopyObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.copyObject(args);
            return null;
        });
    }

    private void removeWithRetry(RemoveObjectArgs args) throws Exception {
        retry(() -> {
            minioClient.removeObject(args);
            return null;
        });
    }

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
                    "-select_streams", "v:0",
                    "-show_entries", "stream=codec_type",
                    "-of", "default=nw=1", url);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            boolean isVideo = false;
            while ((line = br.readLine()) != null) {
                if (line.contains("codec_type=video")) {
                    isVideo = true;
                }
            }
            p.waitFor();
            return isVideo;
        } catch (Exception e) {
            return false;
        }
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
