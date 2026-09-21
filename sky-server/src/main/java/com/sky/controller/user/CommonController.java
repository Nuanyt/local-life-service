package com.sky.controller.user;

import com.sky.constant.MessageConstant;
import com.sky.exception.BaseException;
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
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 用户端通用接口
 * <p>
 * 目前只有图片上传（晒单要传图）。存储和管理端上传是同一套本地磁盘（LocalFileUtil），
 * 分开写一个接口是因为：① 两端登录态不同，管理端接口挂的拦截器要求员工令牌；
 * ② 用户上传更需要约束，这里做了后缀白名单和大小限制
 */
@RestController("userCommonController")
@RequestMapping("/user/common")
@Slf4j
@Api(tags = "C端-通用接口")
public class CommonController {

    /**
     * 允许的图片后缀
     */
    private static final List<String> ALLOWED_EXTENSIONS =
            Arrays.asList("jpg", "jpeg", "png", "gif", "webp");

    /**
     * 单张图片大小上限 5MB
     */
    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    @Autowired
    private LocalFileUtil localFileUtil;

    /**
     * 图片上传（晒单用）
     *
     * @param file 图片文件，表单字段名必须是 file
     * @return 图片访问地址
     */
    @PostMapping("/upload")
    @ApiOperation("图片上传")
    public Result<String> upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BaseException(MessageConstant.UPLOAD_FILE_EMPTY);
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BaseException(MessageConstant.UPLOAD_IMAGE_TOO_LARGE);
        }

        //按后缀做白名单：只靠 Content-Type 是客户端说了算，不可靠
        String extension = getExtension(file.getOriginalFilename());
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BaseException(MessageConstant.UPLOAD_IMAGE_TYPE_ERROR);
        }

        try {
            String fileName = UUID.randomUUID().toString() + "." + extension;
            String filePath = localFileUtil.upload(file.getBytes(), fileName);
            log.info("用户端图片上传成功：{}", filePath);
            return Result.success(filePath);
        } catch (IOException e) {
            log.error("图片上传失败：{}", e.getMessage());
            throw new BaseException(MessageConstant.UPLOAD_FAILED);
        }
    }

    /**
     * 取小写后缀（不带点）。取不到返回 null
     */
    private String getExtension(String originalFilename) {
        if (originalFilename == null) {
            return null;
        }
        int index = originalFilename.lastIndexOf('.');
        if (index < 0 || index == originalFilename.length() - 1) {
            return null;
        }
        return originalFilename.substring(index + 1).toLowerCase();
    }
}
