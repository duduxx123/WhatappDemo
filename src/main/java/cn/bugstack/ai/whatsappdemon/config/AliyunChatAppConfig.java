package cn.bugstack.ai.whatsappdemon.config;

import com.aliyun.auth.credentials.Credential;
import com.aliyun.auth.credentials.provider.StaticCredentialProvider;
import com.aliyun.sdk.service.cams20200606.AsyncClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云 ChatApp AsyncClient 配置（SDK v2）
 */
@Configuration
public class AliyunChatAppConfig {

    @Value("${aliyun.chatapp.access-key-id:}")
    private String accessKeyId;

    @Value("${aliyun.chatapp.access-key-secret:}")
    private String accessKeySecret;

    @Value("${aliyun.chatapp.region:ap-southeast-1}")
    private String region;

    @Value("${aliyun.chatapp.from-phone-number:}")
    private String fromPhoneNumber;

    @Bean
    public AsyncClient aliyunCamsClient() {
        Credential credential = Credential.builder()
                .accessKeyId(accessKeyId)
                .accessKeySecret(accessKeySecret)
                .build();

        StaticCredentialProvider provider = StaticCredentialProvider.create(credential);

        return AsyncClient.builder()
                .credentialsProvider(provider)
                .region(region)
                .build();
    }

    public String getFromPhoneNumber() {
        return fromPhoneNumber;
    }
}
