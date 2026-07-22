package com.gameagent.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.File;
import java.io.IOException;

/**
 * Web MVC 配置 - SPA 路由 fallback
 * 前端是 React SPA，所有非 /api/ 的页面路由（如 /knowledge、/chat 等）
 * 都需要返回 index.html，由 React Router 接管客户端路由。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 头像等上传文件资源映射
        String uploadPath = new File("uploads").getAbsolutePath() + "/";
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + uploadPath);

        // 所有非 API 请求，如果找不到对应静态文件，fallback 到 index.html
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requestedResource = location.createRelative(resourcePath);
                        // 如果资源存在且可读（如 .js/.css/.png 等），直接返回
                        if (requestedResource.exists() && requestedResource.isReadable()) {
                            return requestedResource;
                        }
                        // API 路径不做 SPA fallback，避免干扰 REST 接口
                        if (resourcePath.startsWith("api/") || resourcePath.startsWith("auth/")
                                || resourcePath.startsWith("ws/") || resourcePath.startsWith("admin/")) {
                            return null;
                        }
                        // SPA 路由 fallback 到 index.html
                        Resource index = location.createRelative("index.html");
                        if (index.exists() && index.isReadable()) {
                            return index;
                        }
                        return null;
                    }
                });
    }
}
