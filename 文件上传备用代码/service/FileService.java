package com.atguigu.yupicture2.web.service;

import com.atguigu.yupicture2.web.vo.picture.PictureParserResult;
import io.minio.errors.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

public interface FileService {

    // 上传文件，返回文件的完整访问路径
    String upload(MultipartFile file, String path) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException;

    // 下载文件
    byte[] downloadBytes(String objectName) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException;

    /**
     * 上传图片（包含业务前缀`/folder`名称） 并解析图片
     *
     * @param file               图片文件
     * @param uploadFolderPrefix 上传图片的目录名称（e.g., 用户头像, 轮播图封面）
     * @return 图片解析结果
     */
    PictureParserResult uploadAndParsePicture(MultipartFile file, String uploadFolderPrefix) throws Exception;

    /**
     * 上传图片（包含业务前缀`/folder`名称） 并解析图片
     *
     * @param fileUrl            网络图片url地址
     * @param uploadFolderPrefix 上传图片的目录名称（e.g., 用户头像, 轮播图封面）
     * @return 图片解析结果
     */
    PictureParserResult uploadByUrlAndParsePicture(String fileUrl, String uploadFolderPrefix) throws Exception;
}
