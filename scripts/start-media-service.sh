#!/bin/bash

# 媒体服务启动脚本
# 使用方法: ./start-media-service.sh [dev|test|prod]

set -e

# 默认环境
PROFILE=${1:-dev}

echo "========================================"
echo "启动媒体服务..."
echo "环境: $PROFILE"
echo "========================================"

# 检查Java版本
java -version
if [ $? -ne 0 ]; then
    echo "错误: Java未安装或未配置到PATH"
    exit 1
fi

# 检查FFmpeg
ffmpeg -version > /dev/null 2>&1
if [ $? -ne 0 ]; then
    echo "警告: FFmpeg未找到，请确保FFmpeg已安装并配置到PATH"
fi

# 检查FFprobe
ffprobe -version > /dev/null 2>&1
if [ $? -ne 0 ]; then
    echo "警告: FFprobe未找到，请确保FFprobe已安装并配置到PATH"
fi

# 创建必要的目录
mkdir -p /data/media/output
mkdir -p /data/media/temp
mkdir -p /data/logs
mkdir -p /data/applogs/xxl-job/jobhandler

# 设置权限
chmod 755 /data/media/output
chmod 755 /data/media/temp
chmod 755 /data/logs
chmod 755 /data/applogs/xxl-job/jobhandler

# 进入项目目录
cd "$(dirname "$0")/c-plus-service/c-plus-media-service"

# 编译项目
echo "编译项目..."
mvn clean package -DskipTests

# 启动应用
echo "启动应用..."
JAR_FILE="target/xc-plus-media-service-1.0-SNAPSHOT.jar"
if [ -f "$JAR_FILE" ]; then
    java -jar \
        -Dspring.profiles.active=$PROFILE \
        -Dlogging.file.name=/data/logs/media-service.log \
        -Dxxl.job.executor.log-path=/data/applogs/xxl-job/jobhandler \
        "$JAR_FILE"
else
    echo "错误: 找不到JAR文件 $JAR_FILE"
    exit 1
fi

echo "========================================"
echo "媒体服务启动完成"
echo "========================================"