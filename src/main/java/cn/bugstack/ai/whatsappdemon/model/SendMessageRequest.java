package cn.bugstack.ai.whatsappdemon.model;

import java.util.Map;

/**
 * 发送 WhatsApp 消息请求
 */
public class SendMessageRequest {

    /** 接收方号码，如 8613900001234 */
    private String to;

    /** 发送方号码（WhatsApp 商家号码），如 8613600001234 */
    private String from;

    /** 消息类型: template（模板消息）或 message（任意格式消息） */
    private String type = "message";

    /** 消息详细类型: text, image, video, audio, document, interactive, contacts, location, sticker, reaction */
    private String messageType = "text";

    /** 消息内容（JSON格式） */
    private String content;

    /** 模板 Code（type 为 template 时必填） */
    private String templateCode;

    /** 模板语言（type 为 template 时必填） */
    private String language;

    /** 模板变量参数 */
    private Map<String, String> templateParams;

    /** 子账户空间 ID */
    private String custSpaceId;

    /** 回复的消息 ID（引用回复时使用） */
    private String contextMessageId;

    // ---- Getters and Setters ----

    public String getTo() { return to; }
    public void setTo(String to) { this.to = to; }

    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getMessageType() { return messageType; }
    public void setMessageType(String messageType) { this.messageType = messageType; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getTemplateCode() { return templateCode; }
    public void setTemplateCode(String templateCode) { this.templateCode = templateCode; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public Map<String, String> getTemplateParams() { return templateParams; }
    public void setTemplateParams(Map<String, String> templateParams) { this.templateParams = templateParams; }

    public String getCustSpaceId() { return custSpaceId; }
    public void setCustSpaceId(String custSpaceId) { this.custSpaceId = custSpaceId; }

    public String getContextMessageId() { return contextMessageId; }
    public void setContextMessageId(String contextMessageId) { this.contextMessageId = contextMessageId; }
}
