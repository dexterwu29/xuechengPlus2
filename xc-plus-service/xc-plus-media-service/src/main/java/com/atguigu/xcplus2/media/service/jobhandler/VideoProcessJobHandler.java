package com.atguigu.xcplus2.media.service.jobhandler;

import cn.hutool.core.util.StrUtil;
import com.atguigu.xcplus2.common.exception.MyBusinessException;
import com.atguigu.xcplus2.media.service.MediaFilesService;
import com.atguigu.xcplus2.media.service.MediaProcessHistoryService;
import com.atguigu.xcplus2.media.service.MediaProcessService;
import com.atguigu.xcplus2.model.entity.media.MediaFiles;
import com.atguigu.xcplus2.model.entity.media.MediaProcess;
import com.atguigu.xcplus2.model.entity.media.MediaProcessHistory;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.http.Method;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.util.List;

@Component
public class VideoProcessJobHandler {

    @Resource
    private MediaProcessService mediaProcessService;
    @Resource
    private MediaProcessHistoryService mediaProcessHistoryService;
    @Resource
    private MediaFilesService mediaFilesService;
    @Resource
    private MinioClient minioClient;

    @Value("${videoprocess.ffmpegpath}")
    private String ffmpegPath;

    @XxlJob("videoJobHandler")
    public void handle() throws Exception {
        int shardIndex = XxlJobHelper.getShardIndex();
        int shardTotal = XxlJobHelper.getShardTotal();
        List<MediaProcess> tasks = mediaProcessService.lambdaQuery()
                .eq(MediaProcess::getStatus, "1")
                .last("limit 20")
                .list();
        for (MediaProcess task : tasks) {
            if (!shouldPick(task.getId(), shardIndex, shardTotal)) continue;
            boolean locked = mediaProcessService.lambdaUpdate()
                    .eq(MediaProcess::getId, task.getId())
                    .eq(MediaProcess::getStatus, "1")
                    .set(MediaProcess::getStatus, "4")
                    .update();
            if (!locked) continue;
            try {
                processTask(task);
            } catch (Exception e) {
                mediaProcessService.lambdaUpdate()
                        .eq(MediaProcess::getId, task.getId())
                        .set(MediaProcess::getStatus, "3")
                        .set(MediaProcess::getErrormsg, e.toString())
                        .update();
            }
        }
    }

    private boolean shouldPick(Long id, int shardIndex, int shardTotal) {
        if (shardTotal <= 1) return true;
        long h = Math.abs(id == null ? 0L : id);
        return (h % shardTotal) == shardIndex;
    }

    private void processTask(MediaProcess task) throws Exception {
        String srcBucket = task.getBucket();
        String srcPath = task.getFilePath();
        String fileId = task.getFileId();
        String prefix = fileId.charAt(0) + "/" + fileId.charAt(1) + "/";
        String dstBucket = srcBucket;
        String dstPath = prefix + fileId + ".mp4";
        String srcUrl = minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder().method(Method.GET).bucket(srcBucket).object(srcPath).build()
        );
        File tmpOut = Files.createTempFile("process_", ".mp4").toFile();
        boolean remux = !StrUtil.endWithIgnoreCase(srcPath, ".mp4");
        boolean ok;
        if (remux) {
            ok = com.atguigu.xcplus2.common.utilsByHM.Mp4VideoUtil.remuxToMp4(ffmpegPath, srcUrl, tmpOut.getAbsolutePath());
            if (!ok) {
                ok = com.atguigu.xcplus2.common.utilsByHM.Mp4VideoUtil.transcodeToMp4(ffmpegPath, srcUrl, tmpOut.getAbsolutePath());
            }
        } else {
            ok = true;
        }
        if (!ok) throw new MyBusinessException(null, "视频处理失败");
        try (FileInputStream fis = new FileInputStream(tmpOut)) {
            PutObjectArgs put = PutObjectArgs.builder()
                    .bucket(dstBucket)
                    .object(dstPath)
                    .stream(fis, tmpOut.length(), -1)
                    .contentType("video/mp4")
                    .build();
            minioClient.putObject(put);
        }
        StatObjectResponse stat = minioClient.statObject(StatObjectArgs.builder().bucket(dstBucket).object(dstPath).build());
        MediaProcessHistory history = new MediaProcessHistory();
        BeanUtils.copyProperties(task, history);
        history.setStatus("2");
        history.setUrl("/" + dstBucket + "/" + dstPath);
        history.setFilePath(dstPath);
        history.setErrormsg("");
        mediaProcessHistoryService.save(history);
        mediaProcessService.removeById(task.getId());
        MediaFiles mf = mediaFilesService.getById(fileId);
        if (mf != null) {
            mf.setFilePath(dstPath);
            mf.setUrl("/" + dstBucket + "/" + dstPath);
            mf.setFileSize(stat != null ? stat.size() : 0L);
            mediaFilesService.updateById(mf);
        }
        tmpOut.delete();
    }
}
