package com.atguigu.xcplus2.media.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MinioConfig {
    /**
     * minio客户端端口
     */
    @Value("${minio.endpoint}")
    private String endpoint;

    /**
     * minio客户端用户名
     */
    @Value("${minio.accessKey}")
    private String accessKey;

    /**
     * minio客户端密码
     */
    @Value("${minio.secretKey}")
    private String secretKey;

    /**
     * 创建minio客户端
     *
     * @return minio客户端
     */
    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}