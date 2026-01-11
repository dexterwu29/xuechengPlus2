package com.atguigu.yupicture2.web.service.filestrategy;

import cn.hutool.core.util.ArrayUtil;
import com.atguigu.yupicture2.common.exception.BusinessException;
import com.atguigu.yupicture2.common.result.ResultCodeEnum;
import com.atguigu.yupicture2.web.vo.picture.PictureParserResult;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

@Service
public class MultipartFileUploadService extends AbstractFileUploadTemplate {

    @Override
    protected void validateInput(Object inputSource) {
        if (!(inputSource instanceof MultipartFile file)) {
            // 自定义异常1：输入源不是`MultipartFile`
            throw new BusinessException(ResultCodeEnum.PARAM_ERROR);
        }

        // 1. 非空校验
        if (file.isEmpty()) {
            // 自定义异常2：文件为空
            throw new BusinessException(ResultCodeEnum.PARAM_ERROR);
        }

        // 2. 校验文件类型
        String contentType = file.getContentType();
        // 允许上传的文件类型 写成列表的形式
        final String[] allowFileTypes = new String[]{"image/jpeg", "image/png", "image/gif", "image/webp"};
        if (!ArrayUtil.contains(allowFileTypes, contentType)) {
            // 自定义异常3：文件类型不支持
            throw new BusinessException("待上传的文件类型不支持", ResultCodeEnum.PARAM_ERROR.getCode());
        }

        // 3. 校验文件大小
        long fileSize = file.getSize();
        final long ONE_MB = 1024 * 1024;
        if (fileSize > 2 * ONE_MB) {
            // 自定义异常4：文件大小超过限制 > 2MB
            throw new BusinessException("待上传的图片大小不能超过2MB", ResultCodeEnum.PARAM_ERROR.getCode());
        }
    }

    @Override
    protected String getFileName(Object inputSource) {
        MultipartFile file = (MultipartFile) inputSource;
        return file.getOriginalFilename();
    }

    @Override
    protected InputStream getInputStream(Object inputSource) throws IOException {
        MultipartFile file = (MultipartFile) inputSource;
        return file.getInputStream();
    }

    @Override
    protected long getFileSize(Object inputSource) {
        MultipartFile file = (MultipartFile) inputSource;
        return file.getSize();
    }

    /**
     * 上传 MultipartFile 并解析图片信息
     *
     * @param file               MultipartFile 对象
     * @param uploadFolderPrefix 上传文件夹前缀
     * @return 图片解析结果
     */
    public PictureParserResult uploadAndParsePicture(MultipartFile file, String uploadFolderPrefix) {
        return super.uploadAndParsePicture(file, uploadFolderPrefix);
    }
}