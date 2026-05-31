package com.itheima.ai.controller;

import com.itheima.ai.repository.ChatHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RequiredArgsConstructor
@RestController
@RequestMapping("/ai")
public class CustomerServiceController {

    private final ChatClient serviceChatClient;
    private final ChatHistoryRepository chatHistoryRepository;

    @RequestMapping(value = "/service", produces = "text/html;charset=UTF-8")
    public Flux<String> service(
            @RequestParam(value = "prompt") String prompt,
            @RequestParam(value = "chatId", required = false) String chatId
    ) {
        // 1. 先进行兜底计算，确保无论如何都有一个合法的 ID
        String finalChatId = (chatId == null || chatId.trim().isEmpty()) ? "global_session" : chatId;

        // 2. 必须保存计算后、绝对不为 null 的 finalChatId
        chatHistoryRepository.save("service", finalChatId);

        return serviceChatClient
                .prompt()
                .user(prompt)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, finalChatId))
                .stream()
                .content()
                .onErrorResume(e -> {
                    if (e instanceof java.net.SocketException) {
                        return Flux.just("（网络连接出现问题，请稍后重试...）");
                    }
                    return Flux.just("（服务暂时不可用，请稍后再试...）");
                });
    }
}