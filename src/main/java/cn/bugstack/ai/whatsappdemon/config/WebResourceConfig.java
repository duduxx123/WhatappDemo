package cn.bugstack.ai.whatsappdemon.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 静态资源配置 —— 让上传的媒体文件可以通过 HTTP 访问
 */
@Configuration
public class WebResourceConfig implements WebMvcConfigurer {

    /** 上传文件存储目录 */
    public static final Path UPLOAD_DIR = Paths.get(System.getProperty("user.dir"), "uploads");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 确保目录存在
        UPLOAD_DIR.toFile().mkdirs();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + UPLOAD_DIR.toAbsolutePath() + "/");
    }
}
