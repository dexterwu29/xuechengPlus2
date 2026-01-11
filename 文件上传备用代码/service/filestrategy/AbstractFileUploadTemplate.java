package com.atguigu.yupicture2.web.service.filestrategy;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import com.atguigu.yupicture2.common.exception.BusinessException;
import com.atguigu.yupicture2.common.minio.MinioProperties;
import com.atguigu.yupicture2.common.result.ResultCodeEnum;
import com.atguigu.yupicture2.common.utils.ImgUtil;
import com.atguigu.yupicture2.web.vo.picture.PictureParserResult;
import io.minio.*;
import io.minio.errors.*;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

@Slf4j
public abstract class AbstractFileUploadTemplate {

    @Resource
    protected MinioProperties minioProperties;

    @Resource
    protected MinioClient client;

    /**
     * 模板方法：定义上传并解析图片的通用流程
     *
     * @param inputSource        输入源（可以是MultipartFile或URL字符串）
     * @param uploadFolderPrefix 上传文件夹前缀
     * @return 图片解析结果
     */
    public PictureParserResult uploadAndParsePicture(Object inputSource, String uploadFolderPrefix) {
        try {
            // 1. 校验图片的输入源
            validateInput(inputSource);

            // 2. 获取原始文件名
            String originalFilename = getFileName(inputSource);

            // 3. 处理存储文件名（包含业务前缀）
            String uuid = RandomUtil.randomString(16);
            String formattedDate = DateUtil.formatDate(new Date());
            String fileNameWithExtension = String.format("%s_%s.%s", formattedDate, uuid, FileUtil.getSuffix(originalFilename));
            String path = String.format("%s/%s", uploadFolderPrefix, fileNameWithExtension);

            // 4. 获取用于上传的输入流
            InputStream uploadStream = getInputStream(inputSource);

            // 5. 上传文件
            String uploadUrl = upload(uploadStream, path);

            // 6. 获取用于解析的输入流
            InputStream parseStream = getInputStream(inputSource);

            // 7. 解析图片信息
            String suffix = FileUtil.getSuffix(originalFilename);
            int[] wh = ImgUtil.readWidthHeight(parseStream, suffix, uploadUrl);
            int picWidth = wh[0];
            int picHeight = wh[1];
            double picScale = ImgUtil.calcScale(picWidth, picHeight);

            // 8. 封装并返回图片解析结果
            PictureParserResult result = new PictureParserResult();
            result.setUrl(uploadUrl);
            result.setName(FileUtil.mainName(originalFilename));
            result.setPicSize(getFileSize(inputSource));
            result.setPicWidth(picWidth);
            result.setPicHeight(picHeight);
            result.setPicScale(picScale);
            result.setPicFormat(suffix);

            return result;
        } catch (BusinessException e) {
            // 直接重新抛出业务异常，保持原始错误信息
            throw e;
        } catch (Exception e) {
            log.error("图片上传或解析失败", e);
            throw new BusinessException("图片上传失败", ResultCodeEnum.SERVICE_ERROR.getCode());
        }
    }

    /**
     * 核心上传方法
     *
     * @param inputStream 文件输入流
     * @param path        文件在minio中的存储路径
     * @return 完整的文件访问路径
     */
    protected String upload(InputStream inputStream, String path)
            throws ServerException, InsufficientDataException, ErrorResponseException, IOException,
            NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {
        // 1. 创建存储桶
        String bucketName = getBucketName();

        // 2. 上传文件
        client.putObject(PutObjectArgs.builder()
                .bucket(bucketName)
                .object(path)
                .stream(inputStream, inputStream.available(), -1)
                .build());

        // 3. 返回完整的文件访问路径
        return String.join("/", minioProperties.getEndpoint(), bucketName, path);
    }

    /**
     * 校验当前存储桶是否存在，不存在则创建，存在则直接返回桶名
     *
     * @return 存储桶名
     */
    private String getBucketName()
            throws ErrorResponseException, InsufficientDataException, InternalException, InvalidKeyException,
            InvalidResponseException, IOException, NoSuchAlgorithmException, ServerException, XmlParserException {
        // 1. 存储桶名
        String bucketName = minioProperties.getBucketName();
        boolean bucketExists = client.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
        // 2. 判断存储桶是否存在
        if (!bucketExists) {
            // 不存在则创建存储桶
            client.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
            // 创建Bucket的Policy
            client.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucketName).config(createBucketPolicyConfig(bucketName)).build());
        }
        return bucketName;
    }

    /**
     * 创建Bucket的Policy
     *
     * @param bucketName 存储桶名
     * @return 规则
     */
    private String createBucketPolicyConfig(String bucketName) {
        return """
                {
                  "Statement" : [ {
                    "Action" : "s3:GetObject",
                    "Effect" : "Allow",
                    "Principal" : "*",
                    "Resource" : "arn:aws:s3:::%s/*"
                  } ],
                  "Version" : "2012-10-17"
                }
                """.formatted(bucketName);
    }

    // 抽象方法，由子类实现

    /**
     * 1 校验输入源
     *
     * @param inputSource 输入源
     */
    protected abstract void validateInput(Object inputSource);

    /**
     * 2 获取原始文件名
     *
     * @param inputSource 输入源
     * @return 文件名
     */
    protected abstract String getFileName(Object inputSource);

    /**
     * 3 获取输入流
     *
     * @param inputSource 输入源
     * @return 输入流
     * @throws IOException IO异常
     */
    protected abstract InputStream getInputStream(Object inputSource) throws IOException;

    /**
     * 4 获取文件大小
     *
     * @param inputSource 输入源
     * @return 文件大小
     */
    protected abstract long getFileSize(Object inputSource);
}