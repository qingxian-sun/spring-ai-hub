package com.itheima.ai.controller;

import com.itheima.ai.repository.ChatHistoryRepository;
import com.itheima.ai.service.SpeechService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.content.Media;
import org.springframework.util.MimeType;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Objects;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/ai")
public class ChatController {

    private final ChatClient chatClient;
    private final ChatHistoryRepository chatHistoryRepository;
    private final SpeechService speechService;

    @RequestMapping(value = "/chat", produces = "text/html;charset=UTF-8")
    public Flux<String> chat(
            @RequestParam(value = "prompt") String prompt,
            @RequestParam(value = "chatId") String chatId,
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        String finalChatId = (chatId == null || chatId.trim().isEmpty()) ? "global_session" : chatId;
        chatHistoryRepository.save("chat", finalChatId);

        if (files != null && !files.isEmpty()) {
            MultipartFile file = files.get(0);
            if (isAudio(file)) {
                return audioChat(prompt, finalChatId, file);
            }
            return imageChat(prompt, finalChatId, files);
        }
        return textChat(prompt, finalChatId);
    }

    /** 音频：先转文字，再送入聊天 */
    private Flux<String> audioChat(String prompt, String chatId, MultipartFile audioFile) {
        return Mono.fromCallable(() -> {
                    log.info("Transcribing audio: name={}, size={}",
                            audioFile.getOriginalFilename(), audioFile.getSize());
                    return speechService.transcribe(audioFile);
                })
                .flatMapMany(transcription -> {
                    log.info("Transcription: {}", transcription);
                    String fullPrompt = "用户说：" + prompt + "\n音频内容：" + transcription;
                    return textChat(fullPrompt, chatId);
                })
                .doOnError(e -> log.error("Audio chat error", e));
    }

    /** 图片：使用多模态模型 */
    private Flux<String> imageChat(String prompt, String chatId, List<MultipartFile> files) {
        List<Media> medias = files.stream()
                .map(file -> {
                    log.info("Processing image: name={}, contentType={}, size={}",
                            file.getOriginalFilename(), file.getContentType(), file.getSize());
                    return new Media(
                            MimeType.valueOf(Objects.requireNonNull(file.getContentType())),
                            file.getResource()
                    );
                })
                .toList();

        return chatClient.prompt()
                .user(u -> u.text(prompt).media(medias.toArray(Media[]::new)))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, chatId))
                .stream()
                .content()
                .doOnError(e -> log.error("Image chat error", e));
    }

    private Flux<String> textChat(String prompt, String chatId) {
        return chatClient
                .prompt()
                .user(prompt)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, chatId))
                .stream()
                .content();
    }

    private boolean isAudio(MultipartFile file) {
        String ct = file.getContentType();
        return ct != null && ct.startsWith("audio/");
    }
}
