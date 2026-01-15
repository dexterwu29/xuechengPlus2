# 媒体服务部署指南

## 概述

本文档描述了如何部署和配置学成在线项目的媒体服务，包括视频处理、XXL-Job分布式任务调度等功能。

## 系统要求

### 硬件要求
- CPU: 4核心以上
- 内存: 8GB以上
- 硬盘: 100GB以上（用于视频文件存储）
- 网络: 千兆网络

### 软件要求
- JDK 11+
- Maven 3.6+
- MySQL 5.7+
- Redis 5.0+
- FFmpeg 4.0+
- MinIO Server

## 安装步骤

### 1. 环境准备

#### 1.1 安装FFmpeg
```bash
# Ubuntu/Debian
sudo apt-get update
sudo apt-get install ffmpeg

# CentOS/RHEL
sudo yum install epel-release
sudo yum install ffmpeg

# 验证安装
ffmpeg -version
ffprobe -version
```

#### 1.2 安装MinIO
```bash
# 下载MinIO
wget https://dl.min.io/server/minio/release/linux-amd64/minio
chmod +x minio

# 启动MinIO
./minio server /data/minio --console-address ":9001"
```

#### 1.3 安装MySQL
```sql
-- 创建数据库
CREATE DATABASE itheima_xc_xxl_job CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE xc_plus CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 创建用户并授权
CREATE USER 'root'@'%' IDENTIFIED BY 'mysql';
GRANT ALL PRIVILEGES ON *.* TO 'root'@'%';
FLUSH PRIVILEGES;
```

### 2. 配置文件

#### 2.1 XXL-Job Admin配置
编辑 `xxl-job-admin/src/main/resources/application.properties`:

```properties
# 数据库配置
spring.datasource.url=jdbc:mysql://localhost:3306/itheima_xc_xxl_job?useUnicode=true&characterEncoding=UTF-8&autoReconnect=true&serverTimezone=Asia/Shanghai
spring.datasource.username=root
spring.datasource.password=mysql

# 访问令牌
xxl.job.accessToken=default_token

# 管理员配置
xxl.job.login.username=admin
xxl.job.login.password=123456
```

#### 2.2 媒体服务配置
编辑 `c-plus-media-service/src/main/resources/application.yml`:

```yaml
spring:
  servlet:
    multipart:
      enabled: true
      max-file-size: 1GB
      max-request-size: 1GB
      file-size-threshold: 2KB

media:
  merge:
    semaphore: 3
  retry:
    max: 5
    initialDelayMs: 1000
    maxDelayMs: 15000
  process:
    video:
      max-concurrent-tasks: 3
      task-timeout-minutes: 30
      max-retries: 3
      ffmpeg-path: ffmpeg
      ffprobe-path: ffprobe
      output-dir: /data/media/output
      temp-dir: /data/media/temp
      enable-stream-processing: true

xxl:
  job:
    admin:
      addresses: http://localhost:18088/xxl-job-admin
    accessToken: default_token
    executor:
      app-name: c-plus-media-service
      port: 9999
      log-path: /data/applogs/xxl-job/jobhandler
      log-retention-days: 30
```

### 3. 数据库初始化

#### 3.1 XXL-Job数据库
```bash
# 导入XXL-Job数据库脚本
mysql -u root -p itheima_xc_xxl_job < xxl-job-admin/src/main/resources/db/tables_xxl_job.sql
```

#### 3.2 媒体服务数据库
```sql
-- 创建媒体处理表
USE xc_plus;

CREATE TABLE media_process (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    file_id BIGINT NOT NULL COMMENT '文件ID',
    filename VARCHAR(255) NOT NULL COMMENT '文件名',
    bucket VARCHAR(100) NOT NULL COMMENT '存储桶',
    file_path VARCHAR(500) NOT NULL COMMENT '文件路径',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态: PENDING, PROCESSING, SUCCESS, FAILED',
    create_date DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    finish_date DATETIME COMMENT '完成时间',
    url VARCHAR(500) COMMENT '处理后文件URL',
    errormsg TEXT COMMENT '错误信息',
    INDEX idx_status (status),
    INDEX idx_create_date (create_date),
    INDEX idx_file_id (file_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='媒体处理任务表';
```

### 4. 编译打包

#### 4.1 XXL-Job Admin
```bash
cd xxl-job-admin
mvn clean package -DskipTests
java -jar target/xxl-job-admin-2.3.1.jar
```

#### 4.2 媒体服务
```bash
cd c-plus-media-service
mvn clean package -DskipTests
java -jar target/xc-plus-media-service-1.0-SNAPSHOT.jar
```

### 5. 验证部署

#### 5.1 XXL-Job管理界面
访问 `http://localhost:18088/xxl-job-admin`
- 用户名: admin
- 密码: 123456

#### 5.2 媒体服务测试
访问 `http://localhost:8080/xxl-job-test/test-connection`

#### 5.3 集成测试
```bash
# 运行集成测试
java -jar target/xc-plus-media-service-1.0-SNAPSHOT.jar --spring.profiles.active=test
```

### 6. 配置XXL-Job任务

#### 6.1 添加执行器
1. 登录XXL-Job管理界面
2. 进入"执行器管理"页面
3. 点击"新增执行器"
4. 填写执行器信息：
   - AppName: c-plus-media-service
   - 名称: 媒体处理执行器
   - 机器地址: http://localhost:9999

#### 6.2 添加任务
1. 进入"任务管理"页面
2. 点击"新增任务"
3. 填写任务信息：
   - 执行器: 媒体处理执行器
   - 任务描述: 视频处理任务
   - 负责人: admin
   - Cron表达式: 0 */1 * * * ? (每分钟执行一次)
   - 运行模式: BEAN
   - JobHandler: videoProcessorJobHandler

## 监控和日志

### 日志配置
```yaml
logging:
  level:
    com.atguigu.xcplus2.media: DEBUG
    com.xxl.job: DEBUG
  file:
    name: /data/logs/media-service.log
```

### 监控指标
- 任务执行成功率
- 任务平均执行时间
- 队列长度
- 系统资源使用情况

## 故障排除

### 常见问题

#### 1. XXL-Job连接失败
- 检查访问令牌是否正确
- 检查网络连接
- 检查执行器是否正确注册

#### 2. FFmpeg不可用
- 检查FFmpeg是否正确安装
- 检查环境变量PATH
- 检查配置中的路径

#### 3. 视频处理失败
- 检查视频文件格式
- 检查磁盘空间
- 检查权限设置

### 日志查看
```bash
# 查看应用日志
tail -f /data/logs/media-service.log

# 查看XXL-Job日志
tail -f /data/applogs/xxl-job/jobhandler/jobhandler.log
```

## 性能优化

### 1. 并发处理
- 调整`max-concurrent-tasks`参数
- 使用多个执行器实例
- 负载均衡

### 2. 存储优化
- 使用SSD硬盘
- 配置合适的缓存策略
- 定期清理临时文件

### 3. 网络优化
- 使用内网传输
- 配置CDN加速
- 优化视频编码参数

## 备份和恢复

### 数据备份
```bash
# 备份数据库
mysqldump -u root -p xc_plus > xc_plus_backup.sql
mysqldump -u root -p itheima_xc_xxl_job > xxl_job_backup.sql
```

### 文件备份
```bash
# 备份媒体文件
rsync -av /data/media/ /backup/media/
```

## 安全配置

### 1. 访问控制
- 配置防火墙规则
- 使用HTTPS
- 设置访问令牌

### 2. 数据加密
- 启用MySQL SSL
- 配置MinIO加密
- 敏感信息加密存储

## 联系信息

如有问题，请联系技术支持团队。

---
本文档最后更新时间：2026-01-15