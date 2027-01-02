package com.code2job.code2job.ai;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** Opens the connection to one AI service. The tests replace this class with a fake one. */
@Component
public class ChatModels {

    public ChatModel open(AiSettings.Service service, Duration timeout) {
        // No retries: we go on to the next model instead of waiting.
        return OpenAiChatModel.builder().options(OpenAiChatOptions.builder()
                .baseUrl(service.url()).apiKey(service.name().equals("ollama") ? "ollama" : service.key())
                .model(service.models().getFirst()).timeout(timeout).maxRetries(0).build()).build();
    }
}
