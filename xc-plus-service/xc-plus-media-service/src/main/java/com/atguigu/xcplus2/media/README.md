# 媒资服务模块 - 方法结构文档

## 🏗️ 模块概览

媒资服务模块负责媒资文件的完整生命周期管理，包括文件上传、存储、转码处理和分布式任务执行。集成了MinIO对象存储、FFmpeg视频处理和XXL-Job分布式任务调度。

---

## 📁 服务层结构图

```
media/service/
├── api/                          # API控制器层
├── service/
│   ├── MediaFilesService         # 文件管理服务
│   ├── MediaProcessService       # 视频处理服务
│   ├── MediaProcessHistoryService # 处理历史服务
│   ├── MqMessageService          # 消息队列服务
│   ├── MqMessageHistoryService   # 消息历史服务
│   └── jobhandler/
│       ├── VideoProcessorJobHandler  # 视频处理器
│       └── SampleXxlJob             # XXL-Job示例
└── impl/                         # 服务实现层
    ├── MediaFilesServiceImpl
    ├── MediaProcessServiceImpl
    ├── MediaProcessHistoryServiceImpl
    ├── MqMessageServiceImpl
    └── MqMessageHistoryServiceImpl
```

---

## 1. MediaFilesService & MediaFilesServiceImpl

### 🎯 核心职责
- 文件上传管理（直接上传 & 分片上传）
- MinIO存储操作
- 文件元数据管理
- 视频处理任务创建

### 🔧 公共方法

#### 📂 文件管理方法
```java
PageResult<MediaFiles> queryMediaFilesByPage(Long companyId, PageParams pageParams, MediaQueryParams mediaQueryParams)
```
- **功能**：媒资文件分页查询，支持过滤
- **支持过滤**：filename, fileType, auditStatus
- **排序**：filename 或 createDate（默认：createDate desc）

```java
FileUploadResultVo uploadFile(Long companyId, FileUploadDto uploadDto, byte[] bytes, String folder, String objectName)
```
- **功能**：直接文件上传（仅限非视频文件）
- **特性**：MD5去重、自动内容类型检测
- **限制**：视频文件被拒绝，必须使用分片上传

#### 💾 存储操作方法
```java
void addMediaFilesToMinIO(byte[] bytes, String bucket, String objectName)
```
- **功能**：将文件写入MinIO存储
- **特性**：重试机制、指数退避
- **处理错误**：SlowDown 和网络错误

```java
MediaFiles addMediaFilesToDb(Long companyId, String fileMd5, FileUploadDto uploadDto, String bucket, String objectName)
```
- **功能**：将文件元数据持久化到数据库
- **特性**：事务支持、更新或创建记录

#### 🧩 分片上传方法
```java
CommonResponse<Boolean> checkFile(String fileMd5)
```
- **功能**：检查完整文件是否存在（数据库 + MinIO双重验证）

```java
CommonResponse<Boolean> checkChunk(String fileMd5, int chunk)
```
- **功能**：检查指定分片是否存在于MinIO

```java
CommonResponse<Boolean> uploadChunk(String fileMd5, int chunk, byte[] bytes, String contentType)
```
- **功能**：上传单个分片，带重试机制

```java
CommonResponse<FileUploadResultVo> mergeChunks(Long companyId, String fileMd5, String fileName, int chunkTotal, String mimetype, String fileExt)
```
- **功能**：合并分片为最终文件
- **策略**：大分片服务端合并，小分片流式合并
- **后续处理**：视频分析、自动创建处理任务

### 🔧 关键私有方法

#### 🎬 视频处理分析方法
```java
private boolean ffprobeIsVideo(String url)
```
- **功能**：使用FFprobe判断是否为视频文件
- **分析内容**：编解码器信息、时长、帧数

```java
private boolean isTargetVideoCodec(String codec)
```
- **功能**：检查视频编解码器是否支持
- **支持格式**：H264/AVC/MPEG4

```java
private boolean isTargetAudioCodec(String codec)
```
- **功能**：检查音频编解码器是否支持
- **支持格式**：AAC/MP3

#### 🛠️ 存储工具方法
```java
private boolean checkFileExists(String fileId)
```
- **功能**：文件存在性双重验证（数据库 + MinIO）

```java
private void moveObject(String srcBucket, String srcObject, String dstBucket, String dstObject)
```
- **功能**：在MinIO存储桶间移动对象

---

## 2. MediaProcessService & MediaProcessServiceImpl

### 🎯 核心职责
- 视频处理任务生命周期管理
- 分布式任务抢占和执行
- 任务状态跟踪和历史记录管理
- 幂等任务创建

### 🔧 公共方法

#### 📋 任务管理方法
```java
boolean createVideoProcessTask(String fileId, String filename, String bucket, String filePath, MediaProcessTaskType taskType, String probeSummary)
```
- **功能**：创建新的视频处理任务
- **特性**：幂等创建、probe分析结果存储
- **初始状态**：PENDING

```java
List<MediaProcess> claimPendingTasks(int batchSize, String executorName)
```
- **功能**：原子性抢占待处理任务
- **特性**：分布式锁、分片支持、FIFO排序
- **状态转换**：PENDING → PROCESSING

```java
boolean updateTaskStatus(Long taskId, MediaProcessStatus status, String errMsg)
```
- **功能**：更新任务处理状态
- **支持转换**：PENDING → PROCESSING → SUCCESS/FAILED
- **自动设置**：完成时间（终态）

```java
boolean moveToHistory(MediaProcess process)
```
- **功能**：将已完成任务迁移至历史表
- **特性**：事务迁移、数据一致性
- **操作**：成功后删除原任务记录

```java
boolean isTaskExists(String fileId, MediaProcessTaskType taskType)
```
- **功能**：检查文件是否已存在PENDING状态任务
- **用途**：幂等操作、避免重复处理

### 🔧 关键私有方法

#### 🏗️ 实体构建方法
```java
private MediaProcess buildMediaProcess(String fileId, String filename, String bucket, String filePath, String probeSummary)
```
- **功能**：构建MediaProcess实体，设置默认值

```java
private MediaProcessHistory buildMediaProcessHistory(MediaProcess process)
```
- **功能**：从处理任务创建历史记录

#### ✅ 验证方法
```java
private boolean isValidMediaProcess(MediaProcess process)
```
- **功能**：验证处理任务参数有效性

---

## 3. MediaProcessHistoryService & MediaProcessHistoryServiceImpl

### 🎯 核心职责
- 历史任务数据管理
- 审计跟踪支持

### 🔧 当前状态
- **基础实现**：MyBatis-Plus标准CRUD
- **自定义方法**：暂无
- **扩展性**：为未来功能扩展预留

---

## 4. MqMessageService & MqMessageServiceImpl

### 🎯 核心职责
- 消息队列管理
- 消息持久化

### 🔧 当前状态
- **基础实现**：MyBatis-Plus标准CRUD
- **自定义方法**：暂无
- **预留功能**：为MQ集成准备

---

## 5. MqMessageHistoryService & MqMessageHistoryServiceImpl

### 🎯 核心职责
- 历史消息数据管理
- 消息审计跟踪

### 🔧 当前状态
- **基础实现**：MyBatis-Plus标准CRUD
- **自定义方法**：暂无
- **预留功能**：为消息历史跟踪准备

---

## 6. VideoProcessorJobHandler

### 🎯 核心职责
- 分布式视频处理执行
- 基于FFmpeg的转码和重封装
- XXL-Job集成定时处理

### 🔧 关键方法

#### 🚀 主要执行方法
```java
@XxlJob("videoProcessorJobHandler")
public void handle() throws Exception
```
- **功能**：视频处理任务主入口
- **特性**：分布式分片、批处理、错误处理
- **流程**：初始化 → 抢占任务 → 分片过滤 → 逐个处理

#### ⚙️ 处理核心方法
```java
private void processSingleTask(MediaProcess task) throws Exception
```
- **功能**：处理单个视频任务
- **流程**：下载 → 处理 → 上传 → 验证 → 更新 → 清理

```java
private Mp4VideoUtil.VideoProcessResult executeVideoProcessing(MediaProcess task, String srcUrl, String outputPath)
```
- **功能**：执行适当的处理策略
- **策略**：容器重封装（优先）或完整转码

#### 🎭 策略方法
```java
private Mp4VideoUtil.VideoProcessResult executeContainerRemuxTask(String fileId, String srcUrl, String outputPath)
```
- **功能**：轻量级容器转换（-c copy）
- **特性**：失败时降级到完整转码

```java
private Mp4VideoUtil.VideoProcessResult executeFullTranscodeTask(String fileId, String srcUrl, String outputPath)
```
- **功能**：完整重编码为目标格式
- **编码器**：视频H264，音频AAC

#### 📁 文件管理方法
```java
private void uploadProcessedFile(File tmpFile, String bucket, String object, String fileId)
```
- **功能**：上传处理后的文件到MinIO

```java
private StatObjectResponse validateUploadedFile(String bucket, String object, String fileId)
```
- **功能**：验证上传文件完整性

```java
private void updateMediaFiles(String fileId, String bucket, String filePath, long fileSize)
```
- **功能**：更新MediaFiles记录
- **支持场景**：更新现有记录或创建新记录

#### 🗑️ 清理方法
```java
private void cleanupOriginalFile(String srcBucket, String srcPath, String dstPath, String fileId)
```
- **功能**：清理原始AVI文件（成功转码为MP4后）
- **条件**：仅AVI→MP4转换时删除

```java
private void cleanupTempFile(File tempFile, String fileId)
```
- **功能**：清理临时文件

---

## 🔗 服务依赖关系

### 直接依赖关系
```
MediaFilesService
├── MediaProcessService (创建处理任务)
├── MinioClient (存储操作)
└── StorageUtils (工具函数)

MediaProcessService
├── MediaProcessHistoryMapper (数据迁移)
└── MediaFilesService (可选依赖)

VideoProcessorJobHandler
├── MediaProcessService (任务抢占和状态更新)
├── MediaFilesService (文件元数据更新)
├── MinioClient (文件操作)
└── VideoProcessProperties (配置)
```

### 业务流程关系
```
文件上传流程:
Client → MediaFilesService.uploadFile()
        ↓
        MediaFilesService.mergeChunks()
        ↓
        MediaProcessService.createVideoProcessTask()

处理流程:
XXL-Job → VideoProcessorJobHandler.handle()
         ↓
         MediaProcessService.claimPendingTasks()
         ↓
         VideoProcessorJobHandler.processSingleTask()
         ↓
         MediaProcessService.updateTaskStatus()
         ↓
         MediaProcessService.moveToHistory()
         ↓
         MediaFilesService.updateById()
```

---

## 📊 主要业务流程

### 1. 文件上传流程
```
1. 客户端上传文件（直接或分片）
2. MD5计算和去重检查
3. 视频检测和分析（如适用）
4. 带重试机制的MinIO存储
5. 数据库元数据持久化
6. 视频处理任务创建（仅视频文件）
```

### 2. 视频处理流程
```
1. XXL-Job触发定时执行
2. 分布式任务抢占（原子锁）
3. 基于分片的任务分发
4. FFmpeg处理（优先重封装，失败转码码）
5. 处理后文件MinIO上传
6. 元数据更新和任务完成
7. 历史记录迁移
8. 临时文件和原始文件清理
```

### 3. 任务状态管理
```
PENDING → PROCESSING → SUCCESS/FAILED
    ↓
   moveToHistory()
    ↓
   原记录删除
```

---

## 🛡️ 关键特性和保障

### 可靠性特性
- **重试机制**：MinIO操作的指数退避重试
- **幂等操作**：防止重复任务和上传
- **分布式处理**：分片和原子锁支持扩展性
- **事务管理**：跨操作的数据一致性

### 处理策略
- **智能检测**：自动视频分析和编解码器检测
- **双重策略**：优先重封装，失败转码作为后备
- **质量保证**：处理文件的验证和校验
- **资源管理**：临时文件自动清理

### 错误处理
- **全面日志记录**：详细的操作跟踪
- **优雅降级**：处理失败的备用策略
- **状态跟踪**：完整的任务生命周期可见性
- **恢复支持**：任务重试和恢复能力

---

## 🔧 配置和优化

### 关键配置参数
```properties
# MinIO配置
minio.bucket.files=files
minio.bucket.videofiles=video

# 视频处理配置
videoprocess.ffmpegpath=/usr/bin/ffmpeg
videoprocess.batchsize=20
videoprocess.maxretries=3

# 分片上传配置
media.merge.semaphore=3
media.retry.max=5
media.retry.initialDelayMs=1000
```

### 性能优化建议
- **批处理大小**：根据服务器性能调整batchSize（建议10-50）
- **分片并发**：控制同时合并的文件数量（semaphore）
- **重试策略**：根据网络状况调整重试参数
- **存储策略**：合理设置存储桶和文件路径规则

---

## 📝 开发和维护说明

### 添加新功能
1. 在对应Service接口中定义方法
2. 在ServiceImpl中实现具体逻辑
3. 添加适当的错误处理和日志记录
4. 更新相关单元测试

### 监控和调试
- **日志级别**：生产环境建议INFO级别
- **关键指标**：任务成功率、处理时长、存储使用量
- **错误跟踪**：关注FAILED状态任务和重试次数

### 扩展点
- **处理策略**：可添加新的视频处理算法
- **存储后端**：可支持其他对象存储系统
- **任务调度**：可集成其他调度框架

---

*本文档详细描述了媒资服务模块的完整架构和方法结构，为开发和维护提供了全面的技术参考。*