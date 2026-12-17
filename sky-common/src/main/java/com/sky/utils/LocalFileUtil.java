package com.sky.utils;

import com.sky.constant.MessageConstant;
import com.sky.exception.BaseException;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@Data
@AllArgsConstructor
@Slf4j
public class LocalFileUtil {

    //文件存储的根目录
    private String baseDir;

    //文件访问的路径前缀
    private String urlPrefix;

    /**
     * 文件上传
     *
     * @param bytes
     * @param objectName
     * @return
     */

    //调用方法后的返回结果为调用图片的网址
    public String upload(byte[] bytes, String objectName) {

        File destFile = new File(baseDir, objectName);

        try {
            //目录不存在时先创建，避免首次上传因目录缺失而失败
            File parentFile = destFile.getParentFile();
            if (parentFile != null && !parentFile.exists()) {
                parentFile.mkdirs();
            }
            //将文件写入本地磁盘
            Files.write(destFile.toPath(), bytes);
        } catch (IOException e) {
            log.error("文件写入本地磁盘失败：{}", e.getMessage());
            throw new BaseException(MessageConstant.UPLOAD_FAILED);
        }

        //文件访问路径规则 前缀 + 文件名
        String filePath = urlPrefix + objectName;

        log.info("文件保存到:{}", destFile.getAbsolutePath());
        log.info("文件访问路径:{}", filePath);

        return filePath;
    }
}
