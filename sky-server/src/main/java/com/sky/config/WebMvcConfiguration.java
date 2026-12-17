package com.sky.config;

import com.sky.constant.RedisConstant;
import com.sky.interceptor.LoginInterceptor;
import com.sky.interceptor.RefreshTokenInterceptor;
import com.sky.interceptor.VisitStatisticsInterceptor;
import com.sky.json.JacksonObjectMapper;
import com.sky.properties.JwtProperties;
import com.sky.properties.LocalFileProperties;
import com.sky.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurationSupport;
import springfox.documentation.builders.ApiInfoBuilder;
import springfox.documentation.builders.PathSelectors;
import springfox.documentation.builders.RequestHandlerSelectors;
import springfox.documentation.service.ApiInfo;
import springfox.documentation.spi.DocumentationType;
import springfox.documentation.spring.web.plugins.Docket;

import java.util.List;

/**
 * 配置类，注册web层相关组件
 */
@Configuration
@Slf4j
public class WebMvcConfiguration extends WebMvcConfigurationSupport {

    @Autowired
    private SessionService sessionService;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private LoginInterceptor loginInterceptor;

    @Autowired
    private LocalFileProperties localFileProperties;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;


    /**
     * 注册自定义拦截器
     *
     * @param registry
     */
    protected void addInterceptors(InterceptorRegistry registry) {
        log.info("开始注册自定义拦截器...");

        //员工端：先刷新会话，再校验登录，同一个 RefreshTokenInterceptor 类在这里按员工端的
        //请求头名称与会话前缀再实例化一份
        registry.addInterceptor(new RefreshTokenInterceptor(sessionService, jwtProperties.getAdminTokenName(),
                        RedisConstant.EMP_LOGIN_TOKEN_PREFIX, RedisConstant.EMP_LOGIN_TOKEN_TTL))
                .addPathPatterns("/admin/**")
                .excludePathPatterns("/admin/employee/login")
                .order(0);

        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/admin/**")
                .excludePathPatterns("/admin/employee/login")
                .order(1);

        //用户端：同样先刷新会话、再校验登录，order 小的先执行
        registry.addInterceptor(new RefreshTokenInterceptor(sessionService, jwtProperties.getUserTokenName(),
                        RedisConstant.LOGIN_TOKEN_PREFIX, RedisConstant.LOGIN_TOKEN_TTL))
                .addPathPatterns("/user/**")
                .order(0);

        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/user/**")
                .excludePathPatterns("/user/user/login")
                .excludePathPatterns("/user/shop/status")
                .order(1);

        //用户端访问统计（PV/UV）：放在登录校验之后，这样能读到刷新会话时放进 BaseContext 的用户id，
        //UV 就按「用户维度」算；登录这类不需要登录的接口也会经过这里，此时自动退化成按 IP 算
        registry.addInterceptor(new VisitStatisticsInterceptor(stringRedisTemplate))
                .addPathPatterns("/user/**")
                .order(2);
    }

    /**
     * 通过knife4j生成接口文档
     * @return
     */
    @Bean
    public Docket docket1() {
        log.info("准备生成接口文档...");
        ApiInfo apiInfo = new ApiInfoBuilder()
                .title("外卖交易底座项目接口文档")
                .version("2.0")
                .description("外卖交易底座项目接口文档")
                .build();
        Docket docket = new Docket(DocumentationType.SWAGGER_2)
                .groupName("管理端接口")
                .apiInfo(apiInfo)
                .select()
                //指定生成接口需要扫描的包
                .apis(RequestHandlerSelectors.basePackage("com.sky.controller.admin"))
                .paths(PathSelectors.any())
                .build();
        return docket;
    }

    /**
     * 通过knife4j生成接口文档
     * @return
     */
    @Bean
    public Docket docket2() {
        log.info("准备生成接口文档...");
        ApiInfo apiInfo = new ApiInfoBuilder()
                .title("外卖交易底座项目接口文档")
                .version("2.0")
                .description("外卖交易底座项目接口文档")
                .build();
        Docket docket = new Docket(DocumentationType.SWAGGER_2)
                .groupName("用户端接口")
                .apiInfo(apiInfo)
                .select()
                //指定生成接口需要扫描的包
                .apis(RequestHandlerSelectors.basePackage("com.sky.controller.user"))
                .paths(PathSelectors.any())
                .build();
        return docket;
    }

    /**
     * 设置静态资源映射
     * @param registry
     */
    protected void addResourceHandlers(ResourceHandlerRegistry registry) {
        log.info("开始设置静态资源映射...");
        registry.addResourceHandler("/doc.html").addResourceLocations("classpath:/META-INF/resources/");
        registry.addResourceHandler("/webjars/**").addResourceLocations("classpath:/META-INF/resources/webjars/");

        //将上传文件的访问路径映射到本地磁盘存储目录
        //Windows路径中的反斜杠需要替换为正斜杠，否则Spring解析资源位置时会出错
        String location = "file:" + localFileProperties.getBaseDir().replace("\\", "/");
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        log.info("开始设置上传文件的静态资源映射：/uploads/** -> {}", location);
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }

    /**
     * 扩展Spring MVC框架的消息转化器
     * @param converters
     */
    protected void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        log.info("扩展消息转换器...");
        //创建一个消息转换器对象
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        //需要为消息转换器设置一个对象转换器，对象转换器可以将Java对象序列化为json数据
        converter.setObjectMapper(new JacksonObjectMapper());
        //将自己的消息转化器加入容器中
        converters.add(0,converter);
    }

}
