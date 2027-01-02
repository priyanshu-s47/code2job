package com.code2job.code2job.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** The code2job.ai part of application.properties. */
@ConfigurationProperties("code2job.ai")
public record AiSettings(String provider, List<String> models, String reasoningEffort, Duration timeout, List<Service> services) {

    /** One company, or your own computer, that runs models behind an address of the OpenAI kind. */
    public record Service(String name, String url, String key, List<String> models) {

        /** Ollama needs no key, so it is used only when somebody asks for it by name. */
        boolean usable(String provider) {
            return name.equals("ollama") ? name.equalsIgnoreCase(provider) : key != null && !key.isBlank() && !key.equals("not-set");
        }
    }

    /** Every service that has a key. The one named in AI_PROVIDER comes first, the others help out when its free limit is used up. */
    public List<Service> inOrder() {
        if ("none".equalsIgnoreCase(provider)) {
            return List.of();
        }
        var sorted = services.stream().filter(s -> s.usable(provider))
                .sorted(Comparator.comparing(s -> !s.name().equalsIgnoreCase(provider))).toList();
        if (sorted.isEmpty() || models == null || models.isEmpty()) {
            return sorted;
        }
        // AI_MODELS replaces the models of the first service.
        var first = sorted.getFirst();
        return Stream.concat(Stream.of(new Service(first.name(), first.url(), first.key(), models)), sorted.stream().skip(1)).toList();
    }
}
