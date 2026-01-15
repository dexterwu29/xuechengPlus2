package com.atguigu.xcplus2.model.enums;

import lombok.Getter;

@Getter
public enum MediaProcessTaskType {
    /**
     * 重封装任务 - 仅转换容器格式，保持原始编码
     * 优点：处理速度快，CPU消耗低，质量无损
     * 适用场景：容器格式不合规但编码合规的视频
     */
    CONTAINER_REMUX(1, "Container Remux"),

    /**
     * 转码任务 - 重新编码视频和音频
     * 优点：兼容性好，支持所有格式
     * 缺点：处理时间长，CPU消耗高，可能有质量损失
     * 适用场景：编码格式不合规的视频
     */
    FULL_TRANSCODE(2, "Full Transcode");

    private final int code;
    private final String description;

    MediaProcessTaskType(int code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 获取任务类型的英文标识符
     * 用于日志记录和分支方法命名
     *
     * @return 英文标识符
     */
    public String getEnglishName() {
        switch (this) {
            case CONTAINER_REMUX:
                return "container_remux";
            case FULL_TRANSCODE:
                return "full_transcode";
            default:
                return "unknown";
        }
    }

    public static MediaProcessTaskType fromCode(int code) {
        for (MediaProcessTaskType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown task type code: " + code);
    }
}