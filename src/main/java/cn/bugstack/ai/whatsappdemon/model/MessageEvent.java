package cn.bugstack.ai.whatsappdemon.model;

import java.util.UUID;

/**
 * 消息事件 —— 对话中的每一条记录（发出的消息 / 收到的消息 / 状态变更）
 */
public class MessageEvent {

    /** 事件唯一 ID */
    private String id;

    /** 时间戳（毫秒） */
    private long timestamp;

    /**
     * 事件类型：
     * "outbound" — 你发出的消息
     * "inbound"  — 对方发给你的消息
     * "status"   — 消息状态变更（已发送/已送达/已读/失败）
     */
    private String type;

    /** 对方号码（用于按联系人归类） */
    private String contactPhone;

    /** 发送方号码 */
    private String from;

    /** 接收方号码 */
    private String to;

    /** 消息文本内容（inbound / outbound 时有值） */
    private String content;

    /** WhatsApp 消息 ID */
    private String messageId;

    /** 状态值：Sent / Delivered / Read / Failed / Deleted（仅 status 类型） */
    private String status;

    /** 中文展示文案 */
    private String displayStatus;

    /** 媒体类型：image / video / audio / document，纯文本时为 null */
    private String mediaType;

    /** 媒体 URL（图片、视频等的访问地址） */
    private String mediaUrl;

    public MessageEvent() {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.timestamp = System.currentTimeMillis();
    }

    // ---- 工厂方法 ----

    /** 你发出的消息 */
    public static MessageEvent outbound(String contactPhone, String from, String content, String messageId) {
        MessageEvent e = new MessageEvent();
        e.type = "outbound";
        e.contactPhone = normalize(contactPhone);
        e.from = normalize(from);
        e.to = e.contactPhone;
        e.content = content;
        e.messageId = messageId;
        e.status = "Sent";
        e.displayStatus = "已发送 ✓";
        return e;
    }

    /** 收到的对方消息 */
    public static MessageEvent inbound(String from, String to, String content, String messageId) {
        return inbound(from, to, content, messageId, null, null);
    }

    /** 收到的对方消息（带媒体） */
    public static MessageEvent inbound(String from, String to, String content, String messageId,
                                        String mediaType, String mediaUrl) {
        MessageEvent e = new MessageEvent();
        e.type = "inbound";
        e.contactPhone = normalize(from);
        e.from = normalize(from);
        e.to = normalize(to);
        e.content = content;
        e.messageId = messageId;
        e.mediaType = mediaType;
        e.mediaUrl = mediaUrl;
        e.displayStatus = "";
        return e;
    }

    /** 消息状态变更 */
    public static MessageEvent status(String from, String to, String messageId, String rawStatus) {
        MessageEvent e = new MessageEvent();
        e.type = "status";
        e.contactPhone = normalize(to);
        e.from = normalize(from);
        e.to = normalize(to);
        e.messageId = messageId;
        e.status = rawStatus;
        e.displayStatus = statusLabel(rawStatus);
        return e;
    }

    private static String statusLabel(String s) {
        if (s == null) return "";
        return switch (s) {
            case "Sent"      -> "已发送 ✓";
            case "Delivered" -> "已送达 ✓✓";
            case "Read"      -> "已读 ✓✓";
            case "Failed"    -> "发送失败 ✗";
            case "Deleted"   -> "已删除";
            default          -> s;
        };
    }

    private static String normalize(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[+\\s\\-()]", "");
    }

    // ---- Getters and Setters ----

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }

    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }

    public String getTo() { return to; }
    public void setTo(String to) { this.to = to; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDisplayStatus() { return displayStatus; }
    public void setDisplayStatus(String displayStatus) { this.displayStatus = displayStatus; }

    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }

    public String getMediaUrl() { return mediaUrl; }
    public void setMediaUrl(String mediaUrl) { this.mediaUrl = mediaUrl; }
}
