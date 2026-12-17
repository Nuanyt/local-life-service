package com.sky.config;

import com.sky.properties.LocalFileProperties;
import com.sky.utils.LocalFileUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 配置类，用于创建LocalFileUtil对象
 */
@Configuration
@Slf4j
public class LocalFileConfiguration {

    @Bean // 保证项目启用时调用该方法
    // 保证整个Spring容器里只有一个Util(工具类)对象,如果其他地方已经创建了,这里就不用再创建了
    @ConditionalOnMissingBean
    public LocalFileUtil localFileUtil(LocalFileProperties localFileProperties) {
        log.info("开始创建本地文件上传工具类对象：{}", localFileProperties);
        return new LocalFileUtil(localFileProperties.getBaseDir(), localFileProperties.getUrlPrefix());
    }
}
