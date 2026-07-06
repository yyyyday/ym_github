package com.example.demo.ipc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 进程间通信（IPC）模拟系统 - Spring Boot 启动入口
 * 前后端分离架构：后端提供REST API + SSE实时推送
 */
@SpringBootApplication
public class IPCApplication {

    public static void main(String[] args) {
        SpringApplication.run(IPCApplication.class, args);
        System.out.println("============================================");
        System.out.println("  IPC模拟系统已启动");
        System.out.println("  访问地址: http://localhost:8080");
        System.out.println("============================================");
    }

    /**
     * 配置CORS跨域支持和UTF-8编码
     */
    @Bean
    public WebMvcConfigurer webMvcConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**")
                        .allowedOrigins("*")
                        .allowedMethods("GET", "POST", "DELETE", "OPTIONS")
                        .allowedHeaders("*");
            }

            @Override
            public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
                // 确保StringHttpMessageConverter使用UTF-8编码
                converters.removeIf(converter -> converter instanceof StringHttpMessageConverter);
                StringHttpMessageConverter converter = new StringHttpMessageConverter(StandardCharsets.UTF_8);
                converters.add(0, converter);
            }
        };
    }
}