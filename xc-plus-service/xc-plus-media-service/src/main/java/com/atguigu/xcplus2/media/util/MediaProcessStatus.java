package com.atguigu.xcplus2.media.util;

public enum MediaProcessStatus {
    PENDING("1"),
    SUCCESS("2"),
    FAILED("3"),
    RUNNING("4");
    private final String code;
    MediaProcessStatus(String code) { this.code = code; }
    public String code() { return code; }
}

