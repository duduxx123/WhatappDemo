package cn.bugstack.ai.whatsappdemon.service;

import cn.bugstack.ai.whatsappdemon.config.AliyunChatAppConfig;
import cn.bugstack.ai.whatsappdemon.model.SendMessageRequest;
import com.aliyun.sdk.service.cams20200606.AsyncClient;
import com.aliyun.sdk.service.cams20200606.models.SendChatappMessageRequest;
import com.aliyun.sdk.service.cams20200606.models.SendChatappMessageResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * WhatsApp 消息发送服务（基于阿里云 ChatApp SDK v2）
 */
@Service
public class WhatsappService {

    private static final Logger log = LoggerFactory.getLogger(WhatsappService.class);

    private final AsyncClient aliyunCamsClient;
    private final AliyunChatAppConfig config;

    public WhatsappService(AsyncClient aliyunCamsClient, AliyunChatAppConfig config) {
        this.aliyunCamsClient = aliyunCamsClient;
        this.config = config;
    }

    /**
     * 发送 WhatsApp 消息（同步等待结果）
     */
    public SendChatappMessageResponse sendMessage(SendMessageRequest request) throws Exception {
        String from = StringUtils.hasText(request.getFrom()) ? request.getFrom() : config.getFromPhoneNumber();

        // 去掉 +、空格、横线、括号，阿里云 API 只接受纯数字
        from = normalizePhoneNumber(from);
        String to = normalizePhoneNumber(request.getTo());

        SendChatappMessageRequest.Builder builder = SendChatappMessageRequest.builder()
                .channelType("whatsapp")
                .type(request.getType())
                .to(to)
                .from(from);

        // 模板消息
        if ("template".equals(request.getType())) {
            builder.templateCode(request.getTemplateCode());
            builder.language(request.getLanguage());
            if (request.getTemplateParams() != null && !request.getTemplateParams().isEmpty()) {
                builder.templateParams(request.getTemplateParams());
            }
        }

        // 任意格式消息（普通消息只有在对方回复你之后的24小时内才能发，否则对方收不到，对方回复你之前只能发模板消息）
        if ("message".equals(request.getType())) {
            builder.messageType(request.getMessageType());  //支持文本，图片，视频，文件等
            if (StringUtils.hasText(request.getContent())) {
                builder.content(request.getContent());
            }
        }

        // 可选参数
        if (StringUtils.hasText(request.getCustSpaceId())) {
            builder.custSpaceId(request.getCustSpaceId());
        }
        if (StringUtils.hasText(request.getContextMessageId())) {
            builder.contextMessageId(request.getContextMessageId());
        }

        SendChatappMessageRequest req = builder.build();

        log.info("Sending WhatsApp message: type={}, messageType={}, to={}",
                request.getType(), request.getMessageType(), request.getTo());

        CompletableFuture<SendChatappMessageResponse> future = aliyunCamsClient.sendChatappMessage(req);
        return future.get();
    }

    /**
     * 快速发送文本消息
     */
    public SendChatappMessageResponse sendTextMessage(String to, String text, String from) throws Exception {
        SendMessageRequest request = new SendMessageRequest();
        request.setTo(to);
        request.setFrom(from);
        request.setType("message");
        request.setMessageType("text");
        request.setContent("{\"text\": \"" + escapeJson(text) + "\"}");
        return sendMessage(request);
    }

    /**
     * 发送模板消息
     */
    public SendChatappMessageResponse sendTemplateMessage(String to, String templateCode, String language,
                                                           Map<String, String> params, String from) throws Exception {
        SendMessageRequest request = new SendMessageRequest();
        request.setTo(to);
        request.setFrom(from);
        request.setType("template");
        request.setTemplateCode(templateCode);
        request.setLanguage(language);
        request.setTemplateParams(params);
        return sendMessage(request);
    }

    /**
     * 发送图片消息
     *
     * @param to      接收方号码
     * @param imageUrl 图片的公网可访问 URL
     * @param caption 图片说明（可选）
     * @param from    发送方号码（可选，默认用配置值）
     */
    public SendChatappMessageResponse sendImageMessage(String to, String imageUrl, String caption, String from) throws Exception {
        SendMessageRequest request = new SendMessageRequest();
        request.setTo(to);
        request.setFrom(from);
        request.setType("message");
        request.setMessageType("image");

        // WhatsApp 图片消息的 JSON 格式
        StringBuilder json = new StringBuilder("{\"link\":\"" + escapeJson(imageUrl) + "\"");
        if (caption != null && !caption.isEmpty()) {
            json.append(",\"caption\":\"").append(escapeJson(caption)).append("\"");
        }
        json.append("}");
        request.setContent(json.toString());

        return sendMessage(request);
    }

    /**
     * 获取配置文件中预设的发送方号码
     */
    public String getConfiguredFromNumber() {
        return config.getFromPhoneNumber();
    }

    /**
     * 规范化手机号：去掉 +、空格、横线、括号，只保留数字
     */
    private String normalizePhoneNumber(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[+\\s\\-()]", "");
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
