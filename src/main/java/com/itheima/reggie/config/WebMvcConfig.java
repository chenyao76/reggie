package com.itheima.reggie.config;

import com.itheima.reggie.common.JacksonObjectMapper;
import com.itheima.reggie.interceptor.AuthInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurationSupport;

import java.util.List;

/**
 * Spring MVC 配置：静态资源、JSON 转换器、认证拦截器。
 */
@Slf4j
@Configuration
public class WebMvcConfig extends WebMvcConfigurationSupport {

    private final AuthInterceptor authInterceptor;

    public WebMvcConfig(AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    /**
     * 将 classpath:/backend/ 和 classpath:/front/ 映射到对应 URL
     */
    @Override
    protected void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 静态资源禁用浏览器缓存，避免页面更新后仍显示旧版本（开发/教学环境适用）
        CacheControl noCache = CacheControl.noStore();
        registry.addResourceHandler("/backend/**")
                .addResourceLocations("classpath:/backend/")
                .setCacheControl(noCache);
        registry.addResourceHandler("/front/**")
                .addResourceLocations("classpath:/front/")
                .setCacheControl(noCache);
    }

    /**
     * 注册认证拦截器：白名单由 AuthInterceptor 内部按路径判断
     */
    @Override
    protected void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/**");
    }

    /**
     * 使用自定义 Jackson 映射器：Long 转字符串避免前端精度丢失，统一时间格式
     */
    @Override
    protected void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(new JacksonObjectMapper());
        converters.add(0, converter);
    }
}
