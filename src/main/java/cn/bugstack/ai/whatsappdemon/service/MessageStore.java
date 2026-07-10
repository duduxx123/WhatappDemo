package cn.bugstack.ai.whatsappdemon.service;

import cn.bugstack.ai.whatsappdemon.model.MessageEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * 消息事件内存存储 —— 所有对话消息和状态回调都存这里
 * <p>
 * 按联系人号码分组，支持按时间戳增量拉取（前端轮询用）
 */
@Service
public class MessageStore {

    private static final Logger log = LoggerFactory.getLogger(MessageStore.class);

    /** key = 联系人号码（纯数字）, value = 该联系人的事件列表（按时间排序） */
    private final ConcurrentHashMap<String, List<MessageEvent>> conversations = new ConcurrentHashMap<>();

    /**
     * 存入一个事件
     */
    public void put(MessageEvent event) {
        String phone = event.getContactPhone();
        if (phone == null || phone.isEmpty()) {
            log.warn("事件没有 contactPhone，跳过存储: type={}", event.getType());
            return;
        }
        conversations.compute(phone, (k, list) -> {
            if (list == null) list = new CopyOnWriteArrayList<>();
            list.add(event);
            return list;
        });
        log.info("消息事件已存储: contact={}, type={}, status={}, content={}",
                phone, event.getType(), event.getStatus(),
                event.getContent() != null ? event.getContent().substring(0, Math.min(50, event.getContent().length())) : "");
    }

    /**
     * 获取某个联系人的新事件（晚于 sinceTimestamp）
     */
    public List<MessageEvent> getEventsSince(String contactPhone, long sinceTimestamp) {
        List<MessageEvent> list = conversations.get(contactPhone);
        if (list == null) return Collections.emptyList();
        return list.stream()
                .filter(e -> e.getTimestamp() > sinceTimestamp)
                .collect(Collectors.toList());
    }

    /**
     * 获取某个联系人的全部事件
     */
    public List<MessageEvent> getAllEvents(String contactPhone) {
        List<MessageEvent> list = conversations.get(contactPhone);
        if (list == null) return Collections.emptyList();
        return new ArrayList<>(list);
    }

    /**
     * 获取所有有过对话的联系人号码列表（最近活跃的在前）
     */
    public List<String> getAllContacts() {
        return conversations.entrySet().stream()
                .sorted((a, b) -> {
                    long la = a.getValue().isEmpty() ? 0 : a.getValue().get(a.getValue().size() - 1).getTimestamp();
                    long lb = b.getValue().isEmpty() ? 0 : b.getValue().get(b.getValue().size() - 1).getTimestamp();
                    return Long.compare(lb, la);
                })
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }

    /**
     * 清空（调试用）
     */
    public void clear() {
        conversations.clear();
    }
}
