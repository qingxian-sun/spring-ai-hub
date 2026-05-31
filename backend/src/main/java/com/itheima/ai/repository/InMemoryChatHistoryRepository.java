package com.itheima.ai.repository;

import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class InMemoryChatHistoryRepository implements ChatHistoryRepository {

    // 💡 升级为高效的并发容器，解决多线程安全问题
    private final Map<String, List<String>> chatHistory = new ConcurrentHashMap<>();

    @Override
    public void save(String type, String chatId) {
        // 💡 使用 computeIfAbsent 优雅且原子化地初始化线程安全列表
        List<String> chatIds = chatHistory.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>());

        if (chatIds.contains(chatId)) {
            return;
        }
        chatIds.add(chatId);
    }

    @Override
    public List<String> getChatIds(String type) {
        List<String> chatIds = chatHistory.get(type);
        // 返回新列表，防止外部操作破坏内部容器
        return chatIds == null ? new ArrayList<>() : new ArrayList<>(chatIds);
    }
}