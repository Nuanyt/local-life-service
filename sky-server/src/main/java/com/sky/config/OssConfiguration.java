package com.sky.config;

import com.sky.properties.AliOssProperties;
import com.sky.utils.AliOssUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 配置类，用于创建AliOssUtil对象
 *
 * 注意：阿里云OSS的bucket已不存在，文件上传已改为本地磁盘存储（见LocalFileConfiguration），
 *      此处不再注册AliOssUtil对象。
 *      如需切回OSS，取消下面的注释，并把CommonController里的LocalFileUtil改回AliOssUtil。
 */
@Configuration
@Slf4j
public class OssConfiguration {

//    @Bean // 保证项目启用时调用该方法
//    // 保证整个Spring容器里只有一个Util(工具类)对象,如果其他地方已经创建了,这里就不用再创建了
//    @ConditionalOnMissingBean
//    public AliOssUtil aliOssUtil(AliOssProperties aliOssProperties) {
//        log.info("开始创建阿里云文件上传工具类对象：{}",aliOssProperties);
//        return new AliOssUtil(aliOssProperties.getEndpoint(),
//                aliOssProperties.getAccessKeyId(),
//                aliOssProperties.getAccessKeySecret(),
//                aliOssProperties.getBucketName());
//    }
}
