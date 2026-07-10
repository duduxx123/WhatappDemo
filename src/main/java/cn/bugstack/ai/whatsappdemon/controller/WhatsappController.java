package cn.bugstack.ai.whatsappdemon.controller;

import cn.bugstack.ai.whatsappdemon.model.ApiResponse;
import cn.bugstack.ai.whatsappdemon.model.MessageEvent;
import cn.bugstack.ai.whatsappdemon.model.SendMessageRequest;
import cn.bugstack.ai.whatsappdemon.service.MessageStore;
import cn.bugstack.ai.whatsappdemon.service.WhatsappService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import cn.bugstack.ai.whatsappdemon.config.WebResourceConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

/**
 * WhatsApp 消息控制器
 */
@RestController
@RequestMapping("/api/whatsapp")
public class WhatsappController {

    private static final Logger log = LoggerFactory.getLogger(WhatsappController.class);

    private final WhatsappService whatsappService;
    private final MessageStore messageStore;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    public WhatsappController(WhatsappService whatsappService, MessageStore messageStore) {
        this.whatsappService = whatsappService;
        this.messageStore = messageStore;
    }

    /**
     * 发送 WhatsApp 消息（通用接口）
     */
    @PostMapping("/send")
    public ApiResponse<Map<String, Object>> sendMessage(@RequestBody SendMessageRequest request) {
        log.info("Received send request: type={}, messageType={}, to={}",
                request.getType(), request.getMessageType(), request.getTo());

        try {
            var response = whatsappService.sendMessage(request);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("requestId", response.getBody() != null ? response.getBody().getRequestId() : null);
            data.put("code", response.getBody() != null ? response.getBody().getCode() : null);
            data.put("message", response.getBody() != null ? response.getBody().getMessage() : null);
            data.put("messageId", response.getBody() != null ? response.getBody().getMessageId() : null);

            if ("OK".equals(response.getBody() != null ? response.getBody().getCode() : "")) {
                // 存入消息事件 —— 前端轮询会拿到这条记录
                String content = extractTextContent(request);
                String msgId = response.getBody().getMessageId();
                String from = request.getFrom() != null ? request.getFrom() : whatsappService.getConfiguredFromNumber();
                MessageEvent event = MessageEvent.outbound(request.getTo(), from, content, msgId);
                messageStore.put(event);

                return ApiResponse.success("消息发送成功", data);
            } else {

                return ApiResponse.error(400, response.getBody() != null ? response.getBody().getMessage() : "发送失败");
            }
        } catch (Exception e) {
            log.error("Failed to send WhatsApp message", e);
            return ApiResponse.error(500, "发送失败: " + e.getMessage());
        }
    }

    /**
     * 快速发送文本消息（也存入 MessageStore）
     */
    @PostMapping("/send-text")
    public ApiResponse<Map<String, Object>> sendTextMessage(
            @RequestParam String to,
            @RequestParam String text,
            @RequestParam(required = false) String from) {
        log.info("Sending text message to: {}", to);

        try {
            var response = whatsappService.sendTextMessage(to, text, from);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("requestId", response.getBody() != null ? response.getBody().getRequestId() : null);
            data.put("code", response.getBody() != null ? response.getBody().getCode() : null);
            data.put("messageId", response.getBody() != null ? response.getBody().getMessageId() : null);

            // 存入消息事件
            String msgId = response.getBody() != null ? response.getBody().getMessageId() : null;
            String fromNum = from != null ? from : whatsappService.getConfiguredFromNumber();
            MessageEvent event = MessageEvent.outbound(to, fromNum, text, msgId);
            messageStore.put(event);

            return ApiResponse.success("文本消息发送成功", data);
        } catch (Exception e) {
            log.error("Failed to send text message", e);
            return ApiResponse.error(500, "发送失败: " + e.getMessage());
        }
    }

    /**
     * 轮询拉取某个联系人的新事件（对话页面用）
     *
     * @param contact 联系人号码（对方号码）
     * @param since   时间戳（毫秒），只返回晚于此时间的事件
     */
    @GetMapping("/events")
    public ApiResponse<Map<String, Object>> getEvents(
            @RequestParam String contact,
            @RequestParam(defaultValue = "0") long since) {
        List<MessageEvent> events = messageStore.getEventsSince(contact, since);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("contact", contact);
        data.put("events", events);
        data.put("serverTime", System.currentTimeMillis());
        return ApiResponse.success(data);
    }

    /**
     * 获取所有有过对话的联系人列表
     */
    @GetMapping("/contacts")
    public ApiResponse<Map<String, Object>> getContacts() {
        List<String> contacts = messageStore.getAllContacts();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("contacts", contacts);
        return ApiResponse.success(data);
    }

    /**
     * 获取配置信息（前端自动填充用）
     */
    @GetMapping("/config")
    public ApiResponse<Map<String, Object>> getConfig() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("fromPhoneNumber", whatsappService.getConfiguredFromNumber());
        config.put("baseUrl", baseUrl);
        return ApiResponse.success(config);
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public ApiResponse<String> health() {
        return ApiResponse.success("WhatsApp Service is running");
    }

    /**
     * 上传媒体文件，返回公网可访问的 URL
     */
    @PostMapping("/upload")
    public ApiResponse<Map<String, Object>> uploadMedia(@RequestParam("file") MultipartFile file) {
        try {
            // 生成唯一文件名
            String originalName = file.getOriginalFilename();
            String ext = "";
            if (originalName != null && originalName.contains(".")) {
                ext = originalName.substring(originalName.lastIndexOf("."));  // 获取文件扩展名
            }
            String filename = Instant.now().getEpochSecond() + "_" + UUID.randomUUID().toString().substring(0, 8) + ext;

            // 保存到 uploads 目录
            Path uploadDir = WebResourceConfig.UPLOAD_DIR;
            Files.createDirectories(uploadDir);
            Path target = uploadDir.resolve(filename);
            file.transferTo(target.toFile());

            // 拼接完整公网 URL（配置了 base-url 则用公网地址，否则用相对路径）
            String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
            String url = base + "/uploads/" + filename;
            log.info("文件已上传: {} -> {} ({} KB)", filename, url, file.getSize() / 1024);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("url", url);
            data.put("filename", filename);
            data.put("size", file.getSize());
            return ApiResponse.success("上传成功", data);
        } catch (Exception e) {
            log.error("文件上传失败", e);
            return ApiResponse.error(500, "上传失败: " + e.getMessage());
        }
    }

    /**
     * 发送图片消息
     */
    @PostMapping("/send-image")
    public ApiResponse<Map<String, Object>> sendImage(
            @RequestParam String to,
            @RequestParam String imageUrl,
            @RequestParam(required = false) String caption,
            @RequestParam(required = false) String from) {
        log.info("Sending image to: {}, url={}", to, imageUrl);

        try {
            var response = whatsappService.sendImageMessage(to, imageUrl, caption, from);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("requestId", response.getBody() != null ? response.getBody().getRequestId() : null);
            data.put("code", response.getBody() != null ? response.getBody().getCode() : null);
            data.put("messageId", response.getBody() != null ? response.getBody().getMessageId() : null);

            // 存入 MessageStore
            String msgId = response.getBody() != null ? response.getBody().getMessageId() : null;
            String fromNum = from != null ? from : whatsappService.getConfiguredFromNumber();
            MessageEvent event = MessageEvent.outbound(to, fromNum,
                    caption != null ? "[图片] " + caption : "[图片]", msgId);
            event.setMediaType("image");
            event.setMediaUrl(imageUrl);
            messageStore.put(event);

            return ApiResponse.success("图片消息发送成功", data);
        } catch (Exception e) {
            log.error("Failed to send image", e);
            return ApiResponse.error(500, "发送失败: " + e.getMessage());
        }
    }

    /**
     * 从 SendMessageRequest 中提取可读文本内容
     */
    private String extractTextContent(SendMessageRequest request) {
        if ("template".equals(request.getType())) {
            return "[模板消息] code=" + request.getTemplateCode();
        }
        if (request.getContent() != null) {
            // 尝试从 JSON content 中提取 text 字段
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                var node = mapper.readTree(request.getContent());
                if (node.has("text")) return node.get("text").asText();
                if (node.has("caption")) return "[图片] " + node.get("caption").asText();
            } catch (Exception ignored) {
                // 不是 JSON，直接返回
            }
            return request.getContent();
        }
        return "[" + request.getMessageType() + " 消息]";
    }
}
