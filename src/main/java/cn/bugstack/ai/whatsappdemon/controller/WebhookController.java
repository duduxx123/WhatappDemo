package cn.bugstack.ai.whatsappdemon.controller;

import cn.bugstack.ai.whatsappdemon.model.MessageEvent;
import cn.bugstack.ai.whatsappdemon.service.MessageStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 阿里云 ChatApp Webhook 回调接收控制器
 * <p>
 * 接收两类回调：
 * - ChatAppStatus：消息发送状态报告（已送达/已读/失败）
 * - ChatAppInbound：用户发给商家的上行消息（文字、图片、按钮点击等）
 */
@RestController
@RequestMapping("/webhook")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

    private final MessageStore messageStore;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public WebhookController(MessageStore messageStore) {
        this.messageStore = messageStore;
    }

    /**
     * 状态报告回调 —— 你发的消息送达/已读/失败的通知
     * <p>
     * 阿里云会批量 POST 一个 JSON 数组，每条记录一个消息状态
     */
    @PostMapping("/status")
    public String receiveStatusReport(@RequestBody String rawBody) {
        log.info("=== ChatAppStatus 状态报告回调 ===");
        log.info("Payload: {}", rawBody);
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            if (root.isArray()) {
                for (JsonNode item : root) {
                    String from = item.has("From") ? item.get("From").asText() : "";
                    String to = item.has("To") ? item.get("To").asText() : "";
                    String messageId = item.has("MessageId") ? item.get("MessageId").asText() : "";
                    String status = item.has("Status") ? item.get("Status").asText() : "";

                    MessageEvent event = MessageEvent.status(from, to, messageId, status);
                    messageStore.put(event);
                    log.info("状态更新: {} → {} | {} | {}", from, to, status, messageId);
                }
            }
        } catch (Exception e) {
            log.error("解析状态回调失败", e);
        }
        return "OK";
    }

    /**
     * 上行消息回调 —— 客户发给你的消息
     * <p>
     * 客户在 WhatsApp 里给你发文字/图片/按钮点击，阿里云会推送到这里
     */
    @PostMapping("/inbound")
    public String receiveInboundMessage(@RequestBody String rawBody) {
        log.info("=== ChatAppInbound 上行消息回调 ===");
        log.info("Payload: {}", rawBody);
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            if (root.isArray()) {
                for (JsonNode item : root) {
                    String from = item.has("From") ? item.get("From").asText() : "";
                    String to = item.has("To") ? item.get("To").asText() : "";
                    String messageId = item.has("MessageId") ? item.get("MessageId").asText() : "";
                    String type = item.has("Type") ? item.get("Type").asText() : "";

                    // 提取消息文本
                    String content = extractContent(item);

                    // 提取媒体 URL
                    String mediaType = null;
                    String mediaUrl = null;
                    if (isMediaType(type)) {
                        mediaType = type.toLowerCase();
                        mediaUrl = extractMediaUrl(item);
                    }

                    MessageEvent event = MessageEvent.inbound(from, to, content, messageId, mediaType, mediaUrl);
                    messageStore.put(event);
                    log.info("收到消息: {} → {} | {} {} {}", from, to, content, mediaType, mediaUrl);
                }
            }
        } catch (Exception e) {
            log.error("解析上行消息回调失败", e);
        }
        return "OK";
    }

    /**
     * GET 验证（部分 Webhook 配置需要 GET 验证 URL 可用性）
     */
    @GetMapping("/status")
    public String verifyStatus() {
        return "Webhook Status Endpoint Ready";
    }

    @GetMapping("/inbound")
    public String verifyInbound() {
        return "Webhook Inbound Endpoint Ready";
    }

    /**
     * 从回调 JSON 中提取可读的消息文本
     */
    private String extractContent(JsonNode item) {
        String type = item.has("Type") ? item.get("Type").asText() : "";

        switch (type) {
            case "TEXT":
                if (item.has("Message") && !item.get("Message").isNull()) {
                    return item.get("Message").asText();
                }
                break;
            case "BUTTON":
                if (item.has("Message") && !item.get("Message").isNull()) {
                    return "[按钮] " + item.get("Message").asText();
                }
                break;
            case "IMAGE":
            case "VIDEO":
            case "AUDIO":
            case "DOCUMENT":
            case "STICKER":
                // 尝试从 Message JSON 中提取文件名
                String fileName = tryExtractFileName(item);
                String caption = "";
                if (item.has("Caption") && !item.get("Caption").isNull()) {
                    caption = " — " + item.get("Caption").asText();
                }
                if (fileName != null && !fileName.isEmpty()) {
                    return "[" + getMediaLabel(type) + "] " + fileName + caption;
                }
                return "[" + getMediaLabel(type) + "]" + caption;
            case "LOCATION":
                return "[位置]";
            case "CONTACTS":
                return "[联系人]";
            case "INTERACTIVE":
                if (item.has("Message") && !item.get("Message").isNull()) {
                    return "[交互] " + item.get("Message").asText();
                }
                return "[交互消息]";
            default:
                // 兼容旧格式：尝试 Message 然后 Text
                if (item.has("Message") && !item.get("Message").isNull()) {
                    return item.get("Message").asText();
                }
                if (item.has("Text") && !item.get("Text").isNull()) {
                    return item.get("Text").asText();
                }
                break;
        }
        return "[非文本消息]";
    }

    /**
     * 尝试从 Message JSON 中提取文件名
     */
    private String tryExtractFileName(JsonNode item) {
        if (item.has("Message") && !item.get("Message").isNull()) {
            try {
                JsonNode msgNode = objectMapper.readTree(item.get("Message").asText());
                if (msgNode.has("filename") && !msgNode.get("filename").isNull()) {
                    return msgNode.get("filename").asText();
                }
            } catch (Exception ignored) {
                // Message 不是 JSON
            }
        }
        return null;
    }

    private String getMediaLabel(String type) {
        return switch (type) {
            case "IMAGE" -> "图片";
            case "VIDEO" -> "视频";
            case "AUDIO" -> "语音";
            case "DOCUMENT" -> "文件";
            case "STICKER" -> "贴纸";
            default -> "媒体";
        };
    }

    private boolean isMediaType(String type) {
        return "IMAGE".equals(type) || "VIDEO".equals(type) || "AUDIO".equals(type)
                || "DOCUMENT".equals(type) || "STICKER".equals(type);
    }

    /**
     * 从回调 JSON 中提取媒体资源的 URL
     * <p>
     * 阿里云把图片/视频的 URL 放在 Message 字段里，格式是 JSON 字符串：
     * <pre>{"url":"https://...", "filename":"File.jpg", "id":"...", "mimeType":"image/jpeg"}</pre>
     */
    private String extractMediaUrl(JsonNode item) {
        // 1. 尝试顶层字段名
        String[] candidates = {"ImageUrl", "VideoUrl", "AudioUrl", "DocumentUrl", "Url", "MediaUrl", "Link"};
        for (String key : candidates) {
            if (item.has(key) && !item.get(key).isNull()) {
                return item.get(key).asText();
            }
        }
        // 2. 尝试从 Message 字段（JSON 字符串）中解析 url
        if (item.has("Message") && !item.get("Message").isNull()) {
            try {
                JsonNode msgNode = objectMapper.readTree(item.get("Message").asText());
                if (msgNode.has("url") && !msgNode.get("url").isNull()) {
                    return msgNode.get("url").asText();
                }
            } catch (Exception ignored) {
                // Message 不是 JSON，忽略
            }
        }
        return null;
    }
}
