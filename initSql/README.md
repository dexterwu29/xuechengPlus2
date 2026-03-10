# Nacos 初始化 SQL

## 使用说明

本目录包含 Nacos 配置中心的初始化数据。**请勿直接使用 `nacos-1.4.1.sql` 推送到远程仓库**（若存在则已加入 .gitignore）。

### 本地开发配置

1. 复制 `nacos-1.4.1.example.sql` 为 `nacos-1.4.1.sql`
2. 在 `nacos-1.4.1.sql` 中替换以下占位符为你的实际配置：
   - `YOUR_MYSQL_PASSWORD` - MySQL 数据库密码
   - `YOUR_REDIS_PASSWORD` - Redis 密码
   - `YOUR_SEATA_DB_PASSWORD` - Seata 数据库密码
   - `YOUR_ALIYUN_ACCESS_KEY_ID` / `YOUR_ALIYUN_ACCESS_KEY_SECRET` - 阿里云视频点播
   - `YOUR_QINIU_ACCESS_KEY` / `YOUR_QINIU_SECRET_KEY` - 七牛云存储
   - `YOUR_WECHATPAY_MCH_KEY` - 微信支付商户密钥
   - `YOUR_ALIPAY_APP_PRIVATE_KEY` / `YOUR_ALIPAY_PUBLIC_KEY` - 支付宝密钥
3. 将 `192.168.101.65` 等内网 IP 替换为你的开发环境地址
4. 导入到 Nacos 的 MySQL 数据库

### 黑马虚拟机环境

若使用黑马提供的 192.168.101.65 虚拟机镜像，可直接使用其配套的 nacos 配置导出，或参考 example 文件中的结构进行配置。
