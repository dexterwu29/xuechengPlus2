package com.atguigu.xcplus2.media.service;

import com.atguigu.xcplus2.common.page.PageParams;
import com.atguigu.xcplus2.common.page.PageResult;
import com.atguigu.xcplus2.common.result.CommonResponse;
import com.atguigu.xcplus2.model.dto.media.FileUploadDto;
import com.atguigu.xcplus2.model.dto.media.MediaQueryParams;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.vo.media.FileUploadResultVo;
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
     * @param companyId        机构ID
     * @param pageParams       分页参数
     * @param mediaQueryParams 查询条件
     * @return 分页结果
     */
    PageResult<MediaFiles> queryMediaFilesByPage(Long companyId, PageParams pageParams, MediaQueryParams mediaQueryParams);

    /**
     * 上传文件
     *
     * @param companyId  机构ID
     * @param uploadDto  上传文件信息
     * @param bytes      文件二进制
     * @param folder     目录（为空按年/月/日）
     * @param objectName 对象名（为空用md5+后缀）
     * @return 上传结果
     */
    FileUploadResultVo uploadFile(Long companyId, FileUploadDto uploadDto, byte[] bytes, String folder, String objectName);

    /**
     * 将文件写入 MinIO 存储
     *
     * @param bytes      文件二进制
     * @param bucket     桶名称
     * @param objectName 对象名（包含路径）
     */
    void addMediaFilesToMinIO(byte[] bytes, String bucket, String objectName);

    /**
     * 将文件信息写入数据库（带事务）
     *
     * @param companyId  机构ID
     * @param fileMd5    文件MD5（作为主键）
     * @param uploadDto  上传文件信息
     * @param bucket     桶名称
     * @param objectName 对象名（包含路径）
     * @return 媒资文件记录
     */
    MediaFiles addMediaFilesToDb(Long companyId, String fileMd5, FileUploadDto uploadDto, String bucket, String objectName);

    //region 分片上传服务
    CommonResponse<Boolean> checkFile(String fileMd5);

    CommonResponse<Boolean> checkChunk(String fileMd5, int chunk);

    CommonResponse<Boolean> uploadChunk(String fileMd5, int chunk, byte[] bytes, String contentType);

    CommonResponse<FileUploadResultVo> mergeChunks(Long companyId, String fileMd5, String fileName, int chunkTotal, String mimetype, String fileExt);
    //endregion
}
