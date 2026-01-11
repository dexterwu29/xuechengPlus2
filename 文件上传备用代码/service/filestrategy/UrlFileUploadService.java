package com.atguigu.yupicture2.web.service.filestrategy;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.HttpUtil;
import com.atguigu.yupicture2.common.exception.BusinessException;
import com.atguigu.yupicture2.common.result.ResultCodeEnum;
import com.atguigu.yupicture2.web.vo.picture.PictureParserResult;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

@Service
public class UrlFileUploadService extends AbstractFileUploadTemplate {
    // 缓存下载的文件
    private final ThreadLocal<File> downloadedFile = new ThreadLocal<>();

    @Override
    protected void validateInput(Object inputSource) {
        if (!(inputSource instanceof String fileUrl)) {
            // 自定义异常1：输入源不是`String`
            throw new BusinessException(ResultCodeEnum.PARAM_ERROR);
        }

        // 1. 非空校验
        if (fileUrl.isEmpty()) {
            // 自定义异常2：文件为空
            throw new BusinessException(ResultCodeEnum.PARAM_ERROR);
        }

        // 2. 校验URL格式
        // 测试对象：https://www.codefather.cn/logo.png
        // 2.1 创建URL对象 验证格式
        try {
            new URL(fileUrl);
        } catch (MalformedURLException e) {
            // 自定义异常3：文件URL格式错误
            throw new BusinessException("图片URL无效: " + e.getMessage(), ResultCodeEnum.PARAM_ERROR.getCode());
        }
        // 2.2 校验URL协议
        if (!fileUrl.startsWith("http://") && !fileUrl.startsWith("https://")) {
            // 自定义异常4：文件URL协议错误
            throw new BusinessException("仅支持HTTP或HTTPS协议的图片地址" + fileUrl, ResultCodeEnum.PARAM_ERROR.getCode());
        }
        // 2.3 可选校验：HEAD 请求在部分站点被禁止，跳过强制校验，下载阶段处理
    }

    @Override
    protected String getFileName(Object inputSource) {
        String fileUrl = (String) inputSource;
        // 获取最后路径段并清理参数
        String name = FileUtil.getName(fileUrl);
        int bangIdx = name.indexOf('!');
        if (bangIdx != -1) {
            name = name.substring(0, bangIdx);
        }
        int qIdx = name.indexOf('?');
        if (qIdx != -1) {
            name = name.substring(0, qIdx);
        }
        String suffix = FileUtil.getSuffix(name);
        String lowerSuffix = StrUtil.blankToDefault(suffix, "").toLowerCase();
        String[] allowExt = new String[]{"jpg", "jpeg", "png", "gif", "webp", "bmp"};
        boolean validExt = StrUtil.isNotBlank(lowerSuffix) && java.util.Arrays.asList(allowExt).contains(lowerSuffix);
        if (!validExt) {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(fileUrl).openConnection();
                conn.setRequestMethod("HEAD");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36");
                conn.connect();
                String ct = conn.getContentType();
                Map<String, String> mimeToExt = new HashMap<>();
                mimeToExt.put("image/jpeg", "jpg");
                mimeToExt.put("image/jpg", "jpg");
                mimeToExt.put("image/png", "png");
                mimeToExt.put("image/gif", "gif");
                mimeToExt.put("image/webp", "webp");
                mimeToExt.put("image/bmp", "bmp");
                suffix = mimeToExt.getOrDefault(StrUtil.blankToDefault(ct, "").split(";", 2)[0].trim(), "jpg");
            } catch (Exception ignored) {
                suffix = "jpg";
            }
            String main = FileUtil.mainName(name);
            return main + "." + suffix;
        }
        return name;
    }

    @Override
    protected InputStream getInputStream(Object inputSource) throws IOException {
        String fileUrl = (String) inputSource;
        File cached = downloadedFile.get();
        if (cached != null && cached.exists()) {
            byte[] bytes = FileUtil.readBytes(cached);
            return new java.io.ByteArrayInputStream(bytes);
        }
        String ext = FileUtil.getSuffix(getFileName(inputSource));
        File temp = File.createTempFile("download_", "." + (StrUtil.isBlank(ext) ? "jpg" : ext));
        temp.deleteOnExit();
        try {
            HttpUtil.downloadFile(fileUrl, temp);
        } catch (cn.hutool.http.HttpException e) {
            try (HttpResponse resp = HttpUtil.createGet(fileUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120.0 Safari/537.36")
                    .header("Accept", "image/*")
                    .timeout(15000)
                    .execute()) {
                if (resp.getStatus() >= 200 && resp.getStatus() < 300) {
                    FileUtil.writeFromStream(resp.bodyStream(), temp);
                } else {
                    if (temp.exists()) temp.delete();
                    throw new IOException("图片下载失败: HTTP " + resp.getStatus(), e);
                }
            } catch (Exception ex) {
                if (temp.exists()) temp.delete();
                throw new IOException("图片下载失败: " + ex.getMessage(), ex);
            }
        }
        downloadedFile.set(temp);
        byte[] bytes = FileUtil.readBytes(temp);
        return new java.io.ByteArrayInputStream(bytes);
    }

    @Override
    protected long getFileSize(Object inputSource) {
        File cached = downloadedFile.get();
        if (cached != null && cached.exists()) {
            return cached.length();
        }
        return -1L;
    }

    /**
     * 通过 URL 上传文件并解析图片信息
     *
     * @param fileUrl            文件URL
     * @param uploadFolderPrefix 上传文件夹前缀
     * @return 图片解析结果
     */
    public PictureParserResult uploadByUrlAndParsePicture(String fileUrl, String uploadFolderPrefix) {
        try {
            return super.uploadAndParsePicture(fileUrl, uploadFolderPrefix);
        } finally {
            File cached = downloadedFile.get();
            if (cached != null && cached.exists()) {
                cached.delete();
            }
            downloadedFile.remove();
        }
    }

    @Override
    public PictureParserResult uploadAndParsePicture(Object inputSource, String uploadFolderPrefix) {
        try {
            return super.uploadAndParsePicture(inputSource, uploadFolderPrefix);
        } finally {
            File cached = downloadedFile.get();
            if (cached != null && cached.exists()) {
                cached.delete();
            }
            downloadedFile.remove();
        }
    }
}
