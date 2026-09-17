package com.sky.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
// 配置属性类:读取配置文件的配置项并封装成java类
@ConfigurationProperties(prefix = "sky.local-file")
@Data
public class LocalFileProperties {

    //文件存储的根目录
    private String baseDir;

    //文件访问的路径前缀
    private String urlPrefix;

}
