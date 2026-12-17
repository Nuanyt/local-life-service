package com.sky.controller.admin;

import com.sky.constant.MessageConstant;
import com.sky.result.Result;
import com.sky.utils.LocalFileUtil;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.UUID;

/**
 * 通用接口
 */
@RestController
@RequestMapping("/admin/common") // 请求路径
@Api(tags = "通用接口")
@Slf4j  // 记录日志
public class CommonController {

    //文件上传已由阿里云OSS改为本地磁盘存储，如需切回OSS，将此处改回AliOssUtil即可
    @Autowired
    private LocalFileUtil localFileUtil;

    /**
     * 文件上传
     * @param file
     * @return
     */
    @PostMapping("/upload") // 请求路径
    @ApiOperation("文件上传")
    // 前端返回数据是String类型，参数与前端请求参数file保持一致
    public Result<String> upload(MultipartFile file) {
        log.info("文件上传：{}",file);
        try {
            //原始文件名
            String originalFilename = file.getOriginalFilename();
            //截取原始文件名的后缀   dfdfdf.png    从最后一个.开始截取
            String extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            //构造新文件名称 加上原后缀
            String fileName = UUID.randomUUID().toString() + extension;

            //文件的请求路径
            String filePath = localFileUtil.upload(file.getBytes(), fileName);
            return Result.success(filePath);
        } catch (IOException e) {
            log.error("文件上传失败：{}", e);
        }

        return Result.error(MessageConstant.UPLOAD_FAILED);
    }
}