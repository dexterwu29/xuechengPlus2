package com.atguigu.xcplus2.common.exception;

import lombok.Getter;

/**
 * 统一返回结果状态信息类
 * 错误码规则：5位数字格式 XXYYZZ
 * - XX: HTTP状态码前两位（表示错误类别）
 * - YY: 业务模块代码
 * - ZZ: 具体错误编号
 *
 * @author Dexter
 */
@Getter
public enum ResultCodeEnum {

    // ==================== 2xx 成功 ====================
    SUCCESS(20000, "操作成功"),
    CREATED(20100, "资源已创建"),
    ACCEPTED(20200, "请求已接受但未完成处理"),

    // ==================== 4xx 客户端错误 ====================

    // 400 Bad Request - 请求参数错误
    PARAM_MISSING(40001, "请求参数缺失"),
    PARAM_FORMAT_ERROR(40002, "请求参数格式错误"),
    PARAM_VALIDATION_FAILED(40003, "数据校验失败"),
    PARAM_TYPE_MISMATCH(40004, "参数类型不匹配"),
    PARAM_OUT_OF_RANGE(40005, "参数值超出范围"),

    // 400 文件上传相关
    FILE_FORMAT_NOT_SUPPORTED(40021, "上传文件格式不支持"),
    FILE_SIZE_EXCEEDED(40022, "文件大小超出限制"),
    FILE_UPLOAD_FAILED(40023, "文件上传失败"),
    FILE_NOT_FOUND(40024, "文件不存在"),

    // 400 业务逻辑错误
    BUSINESS_LOGIC_ERROR(40031, "业务逻辑错误"),
    OPERATION_NOT_ALLOWED(40032, "操作不被允许"),
    DATA_INTEGRITY_ERROR(40033, "数据完整性错误"),

    // 401 Unauthorized - 认证失败
    UNAUTHORIZED(40101, "用户未认证"),
    LOGIN_EXPIRED(40102, "登录信息已过期"),
    TOKEN_INVALID(40103, "Token无效"),
    TOKEN_EXPIRED(40104, "Token已过期"),
    TOKEN_MISSING(40105, "Token缺失"),
    CREDENTIALS_INVALID(40106, "用户名或密码错误"),
    ACCOUNT_NOT_EXIST(40107, "账号不存在"),
    PASSWORD_ERROR(40108, "密码错误"),

    // 401 验证码相关
    CAPTCHA_MISSING(40111, "验证码缺失"),
    CAPTCHA_ERROR(40112, "验证码错误"),
    CAPTCHA_EXPIRED(40113, "验证码已过期"),
    SMS_CODE_MISSING(40114, "短信验证码缺失"),
    SMS_CODE_ERROR(40115, "短信验证码错误"),
    SMS_CODE_EXPIRED(40116, "短信验证码已过期"),

    // 403 Forbidden - 权限不足
    ACCESS_FORBIDDEN(40301, "无权限访问该资源"),
    PERMISSION_DENIED(40302, "权限不足"),
    IP_BLOCKED(40303, "IP地址已被禁止访问"),
    ACCOUNT_DISABLED(40304, "账号已被禁用"),
    ACCOUNT_LOCKED(40305, "账号已被锁定"),
    ROLE_NOT_AUTHORIZED(40306, "角色权限不足"),

    // 404 Not Found - 资源不存在
    RESOURCE_NOT_FOUND(40401, "请求的资源不存在"),
    PAGE_NOT_FOUND(40402, "页面未找到"),
    API_NOT_FOUND(40403, "接口不存在"),
    USER_NOT_FOUND(40404, "用户不存在"),
    DATA_NOT_FOUND(40405, "数据不存在"),

    // 405 Method Not Allowed - 请求方法不支持
    METHOD_NOT_ALLOWED(40501, "请求方法不支持"),

    // 408 Request Timeout - 请求超时
    REQUEST_TIMEOUT(40801, "请求超时"),

    // 409 Conflict - 数据冲突
    DATA_CONFLICT(40901, "数据冲突"),
    DUPLICATE_SUBMISSION(40902, "重复提交"),
    USERNAME_EXISTS(40903, "用户名已存在"),
    EMAIL_EXISTS(40904, "邮箱已被注册"),
    PHONE_EXISTS(40905, "手机号已被注册"),
    RESOURCE_IN_USE(40906, "资源正在使用中"),
    STATUS_CONFLICT(40907, "状态冲突"),

    // 410 Gone - 资源已过期
    RESOURCE_EXPIRED(41001, "资源已过期"),
    SESSION_EXPIRED(41002, "会话已过期"),
    LINK_EXPIRED(41003, "链接已过期"),

    // 413 Payload Too Large - 请求体过大
    PAYLOAD_TOO_LARGE(41301, "请求体过大"),

    // 415 Unsupported Media Type - 不支持的媒体类型
    UNSUPPORTED_MEDIA_TYPE(41501, "不支持的媒体类型"),

    // 422 Unprocessable Entity - 无法处理的实体
    UNPROCESSABLE_ENTITY(42201, "数据格式错误"),
    JSON_PARSE_ERROR(42202, "JSON解析失败"),
    XML_PARSE_ERROR(42203, "XML解析失败"),

    // 429 Too Many Requests - 请求过于频繁
    TOO_MANY_REQUESTS(42901, "请求过于频繁，请稍后再试"),
    RATE_LIMIT_EXCEEDED(42902, "超出限流配额"),
    SMS_SEND_TOO_OFTEN(42903, "短信发送过于频繁"),
    API_CALL_LIMIT_EXCEEDED(42904, "API调用次数超限"),

    // ==================== 5xx 服务端错误 ====================

    // 500 Internal Server Error - 服务器内部错误
    INTERNAL_SERVER_ERROR(50001, "服务器内部错误"),
    UNKNOWN_ERROR(50002, "未知错误"),
    NULL_POINTER_ERROR(50003, "空指针异常"),
    CLASS_CAST_ERROR(50004, "类型转换异常"),
    ARITHMETIC_ERROR(50005, "算术运算异常"),

    // 500 数据库相关错误
    DATABASE_ERROR(50011, "数据库错误"),
    SQL_SYNTAX_ERROR(50012, "SQL语法错误"),
    DATABASE_CONNECTION_ERROR(50013, "数据库连接失败"),
    DATA_INTEGRITY_VIOLATION(50014, "数据完整性违规"),
    DEADLOCK_ERROR(50015, "数据库死锁"),

    // 500 第三方服务错误
    THIRD_PARTY_SERVICE_ERROR(50021, "第三方服务调用失败"),
    PAYMENT_SERVICE_ERROR(50022, "支付服务异常"),
    SMS_SERVICE_ERROR(50023, "短信服务异常"),
    EMAIL_SERVICE_ERROR(50024, "邮件服务异常"),
    OSS_SERVICE_ERROR(50025, "对象存储服务异常"),

    // 502 Bad Gateway - 网关错误
    BAD_GATEWAY(50201, "网关错误"),
    UPSTREAM_SERVICE_ERROR(50202, "上游服务错误"),

    // 503 Service Unavailable - 服务不可用
    SERVICE_UNAVAILABLE(50301, "服务暂时不可用"),
    SERVICE_MAINTENANCE(50302, "服务维护中"),
    SERVICE_OVERLOAD(50303, "服务过载"),

    // 504 Gateway Timeout - 网关超时
    GATEWAY_TIMEOUT(50401, "网关超时"),
    UPSTREAM_TIMEOUT(50402, "上游服务响应超时"),

    // 505 HTTP Version Not Supported - HTTP版本不支持
    HTTP_VERSION_NOT_SUPPORTED(50501, "HTTP版本不支持");

    private final Integer code;
    private final String message;

    ResultCodeEnum(Integer code, String message) {
        this.code = code;
        this.message = message;
    }
}
