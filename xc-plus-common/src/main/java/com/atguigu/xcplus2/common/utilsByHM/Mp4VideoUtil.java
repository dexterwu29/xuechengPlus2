package com.atguigu.xcplus2.common.utilsByHM;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;

public class Mp4VideoUtil extends VideoUtil {

private String ffmpeg_path;
    private String ffprobe_path;
    private String video_path;
    private String mp4_name;
    private String mp4folder_path;

public Mp4VideoUtil(String ffmpeg_path, String video_path, String mp4_name, String mp4folder_path) {
        super(ffmpeg_path);
        this.ffmpeg_path = ffmpeg_path;
        this.video_path = video_path;
        this.mp4_name = mp4_name;
        this.mp4folder_path = mp4folder_path;
        this.ffprobe_path = deriveFfprobePath(ffmpeg_path);
    }

    private static String deriveFfprobePath(String ffmpegPath) {
        File ffmpegFile = new File(ffmpegPath);
        File parentDir = ffmpegFile.getParentFile();
        if (parentDir != null) {
            return parentDir.getAbsolutePath() + File.separator + "ffprobe.exe";
        }
        return "ffprobe.exe";
    }

public static class VideoProcessResult {
        private boolean ok;
        private String errMsg;
        private Double duration;
        private Long size;
        private String stdout;

        public VideoProcessResult(boolean ok, String errMsg) {
            this.ok = ok;
            this.errMsg = errMsg;
        }

        public VideoProcessResult(boolean ok, String errMsg, Double duration, Long size, String stdout) {
            this.ok = ok;
            this.errMsg = errMsg;
            this.duration = duration;
            this.size = size;
            this.stdout = stdout;
        }

        public boolean isOk() { return ok; }
        public String getErrMsg() { return errMsg; }
        public Double getDuration() { return duration; }
        public Long getSize() { return size; }
        public String getStdout() { return stdout; }

        public void setOk(boolean ok) { this.ok = ok; }
        public void setErrMsg(String errMsg) { this.errMsg = errMsg; }
        public void setDuration(Double duration) { this.duration = duration; }
        public void setSize(Long size) { this.size = size; }
        public void setStdout(String stdout) { this.stdout = stdout; }
    }

    public static class VideoProbeResult {
        private String container;
        private String videoCodec;
        private String audioCodec;
        private Double duration;
        private Integer frames;
        private boolean ok;
        private String errMsg;

        public VideoProbeResult(boolean ok, String errMsg) {
            this.ok = ok;
            this.errMsg = errMsg;
        }

        public VideoProbeResult(String container, String videoCodec, String audioCodec, Double duration, Integer frames) {
            this.container = container;
            this.videoCodec = videoCodec;
            this.audioCodec = audioCodec;
            this.duration = duration;
            this.frames = frames;
            this.ok = true;
        }

        public boolean isOk() { return ok; }
        public String getErrMsg() { return errMsg; }
        public String getContainer() { return container; }
        public String getVideoCodec() { return videoCodec; }
        public String getAudioCodec() { return audioCodec; }
        public Double getDuration() { return duration; }
        public Integer getFrames() { return frames; }

        public void setOk(boolean ok) { this.ok = ok; }
        public void setErrMsg(String errMsg) { this.errMsg = errMsg; }
        public void setContainer(String container) { this.container = container; }
        public void setVideoCodec(String videoCodec) { this.videoCodec = videoCodec; }
        public void setAudioCodec(String audioCodec) { this.audioCodec = audioCodec; }
        public void setDuration(Double duration) { this.duration = duration; }
        public void setFrames(Integer frames) { this.frames = frames; }
    }

    public static VideoProcessResult remuxToMp4(String ffmpegPath, String inputPathOrUrl, String outputPath) {
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegPath);
            cmd.add("-y");
            cmd.add("-i");
            cmd.add(inputPathOrUrl);
            cmd.add("-map");
            cmd.add("0");
            cmd.add("-c");
            cmd.add("copy");
            cmd.add("-movflags");
            cmd.add("+faststart");
            cmd.add("-f");
            cmd.add("mp4");
            cmd.add(outputPath);
            
            ProcessBuilder builder = new ProcessBuilder(cmd);
            builder.redirectErrorStream(true);
            Process p = builder.start();
            
            String stdout = waitForProcessWithTimeout(p, 10, TimeUnit.MINUTES);
            int exitCode = p.exitValue();
            
            if (exitCode != 0) {
                return new VideoProcessResult(false, "FFmpeg remux failed with exit code: " + exitCode + ", stderr: " + stdout);
            }
            
            File outputFile = new File(outputPath);
            if (!outputFile.exists() || outputFile.length() <= 0) {
                return new VideoProcessResult(false, "Output file not created or empty");
            }
            
            return new VideoProcessResult(true, null, null, outputFile.length(), stdout);
            
        } catch (Exception e) {
            return new VideoProcessResult(false, "Remux exception: " + e.getMessage());
        }
    }

public static VideoProcessResult transcodeToMp4(String ffmpegPath, String inputPathOrUrl, String outputPath, Map<String, String> opts) {
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegPath);
            cmd.add("-y");
            cmd.add("-i");
            cmd.add(inputPathOrUrl);
            
            if (opts != null && opts.containsKey("videoCodec")) {
                cmd.add("-c:v");
                cmd.add(opts.get("videoCodec"));
            } else {
                cmd.add("-c:v");
                cmd.add("libx264");
                cmd.add("-preset");
                cmd.add("veryfast");
                cmd.add("-crf");
                cmd.add("23");
            }
            
            if (opts != null && opts.containsKey("audioCodec")) {
                cmd.add("-c:a");
                cmd.add(opts.get("audioCodec"));
            } else {
                cmd.add("-c:a");
                cmd.add("aac");
                cmd.add("-b:a");
                cmd.add("128k");
            }
            
            cmd.add("-movflags");
            cmd.add("+faststart");
            cmd.add(outputPath);
            
            ProcessBuilder builder = new ProcessBuilder(cmd);
            builder.redirectErrorStream(true);
            Process p = builder.start();
            
            String stdout = waitForProcessWithTimeout(p, 30, TimeUnit.MINUTES);
            int exitCode = p.exitValue();
            
            if (exitCode != 0) {
                return new VideoProcessResult(false, "FFmpeg transcode failed with exit code: " + exitCode + ", stderr: " + stdout);
            }
            
            File outputFile = new File(outputPath);
            if (!outputFile.exists() || outputFile.length() <= 0) {
                return new VideoProcessResult(false, "Output file not created or empty");
            }
            
            return new VideoProcessResult(true, null, null, outputFile.length(), stdout);
            
        } catch (Exception e) {
            return new VideoProcessResult(false, "Transcode exception: " + e.getMessage());
        }
    }

    //清除已生成的mp4
    private void clear_mp4(String mp4_path) {
        //删除原来已经生成的m3u8及ts文件
        File mp4File = new File(mp4_path);
        if (mp4File.exists() && mp4File.isFile()) {
            mp4File.delete();
        }
    }

    /**
     * 视频编码，生成mp4文件
     *
     * @return 成功返回success，失败返回控制台日志
     */
    public String generateMp4() {
        //清除已生成的mp4
//        clear_mp4(mp4folder_path+mp4_name);
        clear_mp4(mp4folder_path);
        /* 流媒体程序员编写：
        ffmpeg.exe -i  lucene.avi -c:v libx264 -s 1280x720 -pix_fmt yuv420p -b:a 63k -b:v 753k -r 18 .\lucene.mp4
         */
        List<String> commend = new ArrayList<String>();
        //commend.add("D:\\Program Files\\ffmpeg-20180227-fa0c9d6-win64-static\\bin\\ffmpeg.exe");
        commend.add(ffmpeg_path);
        commend.add("-i");
//        commend.add("D:\\BaiduNetdiskDownload\\test1.avi");
        commend.add(video_path);
        commend.add("-c:v");
        commend.add("libx264");
        commend.add("-y");//覆盖输出文件
        commend.add("-s");
        commend.add("1280x720");
        commend.add("-pix_fmt");
        commend.add("yuv420p");
        commend.add("-b:a");
        commend.add("63k");
        commend.add("-b:v");
        commend.add("753k");
        commend.add("-r");
        commend.add("18");
//        commend.add(mp4folder_path  + mp4_name );
        commend.add(mp4folder_path);
        String outstring = null;
        try {
            ProcessBuilder builder = new ProcessBuilder();
            builder.command(commend);
            //将标准输入流和错误输入流合并，通过标准输入流程读取信息
            builder.redirectErrorStream(true);
            Process p = builder.start();
            outstring = waitForProcess(p);

        } catch (Exception ex) {

            ex.printStackTrace();

        }
//        Boolean check_video_time = this.check_video_time(video_path, mp4folder_path + mp4_name);
        Boolean check_video_time = this.check_video_time(video_path, mp4folder_path);
        if (!check_video_time) {
            return outstring;
        } else {
            return "success";
        }
    }

public static VideoProbeResult probe(String inputPathOrUrl) {
        return probe(inputPathOrUrl, "ffprobe.exe");
    }

    public static VideoProbeResult probe(String inputPathOrUrl, String ffprobePath) {
        try {
            List<String> cmd = new ArrayList<>();
            cmd.add(ffprobePath);
            cmd.add("-v");
            cmd.add("quiet");
            cmd.add("-print_format");
            cmd.add("json");
            cmd.add("-show_format");
            cmd.add("-show_streams");
            cmd.add(inputPathOrUrl);
            
            ProcessBuilder builder = new ProcessBuilder(cmd);
            builder.redirectErrorStream(true);
            Process p = builder.start();
            
            String stdout = waitForProcessWithTimeout(p, 1, TimeUnit.MINUTES);
            int exitCode = p.exitValue();
            
            if (exitCode != 0) {
                return new VideoProbeResult(false, "FFprobe failed with exit code: " + exitCode + ", stderr: " + stdout);
            }
            
            return parseProbeOutput(stdout);
            
        } catch (Exception e) {
            return new VideoProbeResult(false, "Probe exception: " + e.getMessage());
        }
    }

    private static VideoProbeResult parseProbeOutput(String jsonOutput) {
        try {
            String container = null;
            String videoCodec = null;
            String audioCodec = null;
            Double duration = null;
            Integer frames = null;
            
            String[] lines = jsonOutput.split("\n");
            for (String line : lines) {
                line = line.trim();
                if (line.contains("\"format_name\"")) {
                    container = extractStringValue(line);
                } else if (line.contains("\"duration\"")) {
                    duration = extractDoubleValue(line);
                } else if (line.contains("\"codec_name\"")) {
                    if (videoCodec == null && line.contains("\"codec_type\": \"video\"")) {
                        videoCodec = extractStringValue(line);
                    } else if (audioCodec == null && line.contains("\"codec_type\": \"audio\"")) {
                        audioCodec = extractStringValue(line);
                    }
                } else if (line.contains("\"nb_frames\"")) {
                    frames = extractIntValue(line);
                }
            }
            
            return new VideoProbeResult(container, videoCodec, audioCodec, duration, frames);
            
        } catch (Exception e) {
            return new VideoProbeResult(false, "Failed to parse probe output: " + e.getMessage());
        }
    }

    private static String extractStringValue(String line) {
        int start = line.indexOf(": \"");
        if (start >= 0) {
            start += 3;
            int end = line.indexOf("\"", start);
            if (end > start) {
                return line.substring(start, end);
            }
        }
        return null;
    }

    private static Double extractDoubleValue(String line) {
        int start = line.indexOf(": ");
        if (start >= 0) {
            start += 2;
            int end = line.indexOf(",", start);
            if (end < 0) end = line.indexOf("}", start);
            if (end > start) {
                try {
                    return Double.parseDouble(line.substring(start, end));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private static Integer extractIntValue(String line) {
        int start = line.indexOf(": ");
        if (start >= 0) {
            start += 2;
            int end = line.indexOf(",", start);
            if (end < 0) end = line.indexOf("}", start);
            if (end > start) {
                try {
                    return Integer.parseInt(line.substring(start, end).replaceAll("[^0-9]", ""));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private static String waitForProcessWithTimeout(Process p, long timeout, TimeUnit timeUnit) throws InterruptedException, IOException {
        StringBuilder sb = new StringBuilder();
        long startTime = System.currentTimeMillis();
        long timeoutMillis = timeUnit.toMillis(timeout);
        
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
                
                if (System.currentTimeMillis() - startTime > timeoutMillis) {
                    p.destroyForcibly();
                    throw new RuntimeException("Process timeout after " + timeout + " " + timeUnit.toString().toLowerCase());
                }
            }
        }
        
        if (!p.waitFor(timeout, timeUnit)) {
            p.destroyForcibly();
            throw new RuntimeException("Process timeout after " + timeout + " " + timeUnit.toString().toLowerCase());
        }
        
        return sb.toString();
    }

    private static String waitForProcess(Process p) {
        StringBuilder sb = new StringBuilder();
        try {
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            p.waitFor();
        } catch (Exception ignore) {
        }
        return sb.toString();
    }

    public static void main(String[] args) throws IOException {
        //ffmpeg的路径
        String ffmpeg_path = "D:\\soft\\ffmpeg\\ffmpeg.exe";//ffmpeg的安装位置
        //源avi视频的路径
        String video_path = "D:\\develop\\bigfile_test\\nacos01.avi";
        //转换后mp4文件的名称
        String mp4_name = "nacos01.mp4";
        //转换后mp4文件的路径
        String mp4_path = "D:\\develop\\bigfile_test\\nacos01.mp4";
        //创建工具类对象
        Mp4VideoUtil videoUtil = new Mp4VideoUtil(ffmpeg_path, video_path, mp4_name, mp4_path);
        //开始视频转换，成功将返回success
        String s = videoUtil.generateMp4();
        System.out.println(s);
    }
}
