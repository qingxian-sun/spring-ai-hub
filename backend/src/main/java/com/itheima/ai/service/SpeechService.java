package com.itheima.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.io.InputStreamResource;

import java.util.Map;

@Service
public class SpeechService {

    @Value("${spring.ai.openai.api-key}")
    private String apiKey;

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public String transcribe(MultipartFile audioFile) {
        try {
            String fileUrl = uploadFile(audioFile);
            String taskId = submitTask(fileUrl);
            return waitForResult(taskId);
        } catch (Exception e) {
            throw new RuntimeException("语音识别失败: " + e.getMessage(), e);
        }
    }

    private String uploadFile(MultipartFile audioFile) throws Exception {
        MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("files", new InputStreamResource(audioFile.getInputStream()))
                .filename(audioFile.getOriginalFilename())
                .contentType(MediaType.parseMediaType(
                        audioFile.getContentType() != null ? audioFile.getContentType() : "audio/mpeg"));

        String response = restClient.post()
                .uri("https://dashscope.aliyuncs.com/api/v1/files")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(builder.build())
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(response);
        JsonNode files = root.path("data").path("uploaded_files");
        if (files.isArray() && !files.isEmpty()) {
            String fileId = files.get(0).path("file_id").asText();
            return "file://" + fileId;
        }
        throw new RuntimeException("文件上传失败: " + response);
    }

    /** 提交异步ASR任务，返回 taskId */
    private String submitTask(String fileUrl) throws Exception {
        Map<String, Object> body = Map.of(
                "model", "paraformer-v2",
                "input", Map.of("file_urls", new String[]{fileUrl}),
                "parameters", Map.of("async", true)
        );

        String response = restClient.post()
                .uri("https://dashscope.aliyuncs.com/api/v1/services/audio/asr/transcription")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        JsonNode root = objectMapper.readTree(response);
        String taskId = root.path("output").path("task_id").asText();
        if (taskId == null || taskId.isEmpty()) {
            throw new RuntimeException("提交任务失败: " + response);
        }
        return taskId;
    }

    /** 轮询等待异步任务完成 */
    private String waitForResult(String taskId) throws Exception {
        int maxRetries = 30;
        for (int i = 0; i < maxRetries; i++) {
            Thread.sleep(2000);

            String response = restClient.get()
                    .uri("https://dashscope.aliyuncs.com/api/v1/tasks/" + taskId)
                    .header("Authorization", "Bearer " + apiKey)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            String status = root.path("output").path("task_status").asText();
            if ("SUCCEEDED".equals(status)) {
                JsonNode results = root.path("output").path("results");
                if (results.isArray() && !results.isEmpty()) {
                    return results.get(0).path("transcription").path("text").asText("");
                }
                return "";
            } else if ("FAILED".equals(status)) {
                throw new RuntimeException("ASR任务失败: " + response);
            }
        }
        throw new RuntimeException("ASR任务超时");
    }
}
