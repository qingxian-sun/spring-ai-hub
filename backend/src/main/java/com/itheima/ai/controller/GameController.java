package com.itheima.ai.controller;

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
public class GameController {

    private final ChatClient gameChatClient;

    @RequestMapping(value = "/game", produces = "text/html;charset=UTF-8")
    public Flux<String> chat(
            @RequestParam(value = "prompt") String prompt,
            @RequestParam(value = "chatId", required = false) String chatId
    ) {
        String finalChatId = (chatId == null || chatId.trim().isEmpty()) ? "global_session" : chatId;

        return gameChatClient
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
