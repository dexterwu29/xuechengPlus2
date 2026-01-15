package com.atguigu.xcplus2.model.enums;

import lombok.Getter;

@Getter
public enum MediaProcessStatus {
    PENDING(1, "待处理"),
    PROCESSING(4, "处理中"),
    SUCCESS(2, "处理成功"),
    FAILED(3, "处理失败");

    private final int code;
    private final String description;

    MediaProcessStatus(int code, String description) {
        this.code = code;
        this.description = description;
    }

    public static MediaProcessStatus fromCode(int code) {
        for (MediaProcessStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown status code: " + code);
    }
}