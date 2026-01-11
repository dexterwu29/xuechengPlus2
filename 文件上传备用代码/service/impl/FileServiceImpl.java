package com.atguigu.yupicture2.web.service.impl;

import com.atguigu.yupicture2.common.minio.MinioProperties;
import com.atguigu.yupicture2.web.service.FileService;
import com.atguigu.yupicture2.web.service.filestrategy.MultipartFileUploadService;
import com.atguigu.yupicture2.web.service.filestrategy.UrlFileUploadService;
import com.atguigu.yupicture2.web.vo.picture.PictureParserResult;
import io.minio.*;
import io.minio.errors.*;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

@Slf4j
@Service
public class FileServiceImpl implements FileService {

    @Resource
    private MinioProperties minioProperties;

    @Resource
    private MinioClient client;

    @Resource
    private MultipartFileUploadService multipartFileUploadService;

    @Resource
    private UrlFileUploadService urlFileUploadService;

    // region 上传文件

    /**
     * 最核心的上传文件流程<EP05>模板方法引入后，仅供测试方法使用
     * <p>
     * 即创建存储桶，上传文件，返回文件访问路径
     *
     * @param file 待上传的[通用]文件
     * @param path 文件在minio中的存储路径，在桶名之后
     * @return 完整的文件访问路径
     */
    @Override
    public String upload(MultipartFile file, String path) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {
        // 1.创建存储桶
        String bucketName = getBucketName();

        // 2.上传文件 ☆
        client.putObject(PutObjectArgs.builder()
                .bucket(bucketName)
                .object(path)
                // 文件输入流
                .stream(file.getInputStream(), file.getSize(), -1)
                .contentType(file.getContentType()).build());
        // 3.返回完整的文件访问路径
        return String.join("/", minioProperties.getEndpoint(), bucketName, path);
    }

    /**
     * 校验当前存储桶是否存在，不存在则创建，存在则直接返回桶名
     *
     * @return 存储桶名
     */
    private String getBucketName() throws ErrorResponseException, InsufficientDataException, InternalException, InvalidKeyException, InvalidResponseException, IOException, NoSuchAlgorithmException, ServerException, XmlParserException {
        // 1.存储桶名
        String bucketName = minioProperties.getBucketName();
        boolean bucketExists = client.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
        // 2.判断存储桶是否存在 ☆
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

    /**
     * 自定义的图片上传方法1，业务相关，鱼皮云图库ref【通过`MultipartFile file`上传】
     *
     * @param file               图片文件
     * @param uploadFolderPrefix 上传图片的目录名称（e.g., 用户头像, 轮播图封面）
     * @return 图片解析结果
     */
    @Override
    public PictureParserResult uploadAndParsePicture(MultipartFile file, String uploadFolderPrefix) throws Exception {
        return multipartFileUploadService.uploadAndParsePicture(file, uploadFolderPrefix);
    }

    /**
     * 自定义的图片上传方法2，业务相关，鱼皮云图库ref【通过url上传】
     *
     * @param fileUrl            网络图片url地址
     * @param uploadFolderPrefix 上传图片的目录名称（e.g., 用户头像, 轮播图封面）
     * @return 图片解析结果
     */
    @Override
    public PictureParserResult uploadByUrlAndParsePicture(String fileUrl, String uploadFolderPrefix) throws Exception {
        return urlFileUploadService.uploadByUrlAndParsePicture(fileUrl, uploadFolderPrefix);
    }

    // endregion

    // region 下载文件

    /**
     * 下载文件，方式1，参考鱼皮的文件下载
     * <p>
     * 即得到从对象存储下载的字节流，之后写入到响应response对象中，注意下载专属的响应头
     *
     * @param path 存储桶名`/`的路径
     * @return 文件字节数据
     */
    @Override
    public byte[] downloadBytes(String path) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {
        String bucketName = minioProperties.getBucketName();
        try (GetObjectResponse resp = client.getObject(GetObjectArgs.builder()
                .bucket(bucketName)
                .object(path).build())) {
            return resp.readAllBytes();
        }
    }

    // endregion
}
