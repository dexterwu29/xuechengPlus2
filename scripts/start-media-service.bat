@echo off
setlocal enabledelayedexpansion

REM 媒体服务启动脚本 (Windows版本)
REM 使用方法: start-media-service.bat [dev|test|prod]

set "PROFILE=%1"
if "%PROFILE%"=="" set "PROFILE=dev"

echo ========================================
echo 启动媒体服务...
echo 环境: %PROFILE%
echo ========================================

REM 检查Java版本
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo 错误: Java未安装或未配置到PATH
    pause
    exit /b 1
)

REM 检查FFmpeg
ffmpeg -version >nul 2>&1
if %errorlevel% neq 0 (
    echo 警告: FFmpeg未找到，请确保FFmpeg已安装并配置到PATH
)

REM 检查FFprobe
ffprobe -version >nul 2>&1
if %errorlevel% neq 0 (
    echo 警告: FFprobe未找到，请确保FFprobe已安装并配置到PATH
)

REM 创建必要的目录
if not exist "D:\data\media\output" mkdir "D:\data\media\output"
if not exist "D:\data\media\temp" mkdir "D:\data\media\temp"
if not exist "D:\data\logs" mkdir "D:\data\logs"
if not exist "D:\data\applogs\xxl-job\jobhandler" mkdir "D:\data\applogs\xxl-job\jobhandler"

REM 进入项目目录
cd /d "%~dp0c-plus-service\c-plus-media-service"

REM 编译项目
echo 编译项目...
call mvn clean package -DskipTests
if %errorlevel% neq 0 (
    echo 错误: Maven编译失败
    pause
    exit /b 1
)

REM 启动应用
echo 启动应用...
set "JAR_FILE=target\xc-plus-media-service-1.0-SNAPSHOT.jar"
if exist "%JAR_FILE%" (
    java -jar ^
        -Dspring.profiles.active=%PROFILE% ^
        -Dlogging.file.name=D:\data\logs\media-service.log ^
        -Dxxl.job.executor.log-path=D:\data\applogs\xxl-job\jobhandler ^
        "%JAR_FILE%"
) else (
    echo 错误: 找不到JAR文件 %JAR_FILE%
    pause
    exit /b 1
)

echo ========================================
echo 媒体服务启动完成
echo ========================================
pause