# XXL-Job 本地配置说明

本目录的 `application.properties` 已脱敏，仅含占位符。本地开发请：

1. 复制 `application.properties.example` 为 `application-local.properties`
2. 在 `application-local.properties` 中替换占位符为真实配置
3. 启动时添加 JVM 参数：`-Dspring.profiles.active=local`

或使用环境变量覆盖数据库、邮箱等配置。
