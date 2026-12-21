package com.sidebsoftware.jokester;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.stereotype.Service;

/** Asks the configured chat model for a fresh joke. */
@Service
public class JokeService {

    static final String SYSTEM_PROMPT = """
            You are a comedian. Reply with exactly one short, clean, family-friendly joke and nothing else: no preamble, no explanation, no surrounding quotation marks.
            """;

    private static final String OBSERVATION_NAME = "jokester.joke.generate";
    private static final String OUTCOME_KEY = "joke.outcome";
    private static final String TOPIC_LENGTH_KEY = "joke.topic.length";

    private final ChatClient chatClient;
    private final ObservationRegistry observationRegistry;

    public JokeService(ChatClient.Builder builder, ObservationRegistry observationRegistry) {
        this.chatClient = builder.defaultSystem(SYSTEM_PROMPT).build();
        this.observationRegistry = observationRegistry;
    }

    /**
     * @param topic what the joke should be about
     * @return the joke text, trimmed and without surrounding quotes
     * @throws JokeGenerationException if the model call fails, is cut off, or
     *                                 returns nothing usable
     */
    public String tellJoke(String topic) {
        // Topics are free text and may be personal, so only their length is recorded.
        Observation observation = Observation.createNotStarted(OBSERVATION_NAME, observationRegistry)
                .contextualName("generate joke")
                .lowCardinalityKeyValue(OUTCOME_KEY, "success")
                .highCardinalityKeyValue(TOPIC_LENGTH_KEY, String.valueOf(topic.length()));
        return observation.observe(() -> generateJoke(topic, observation));
    }

    private String generateJoke(String topic, Observation observation) {
        ChatResponse response;
        try {
            String prompt = String.format("Tell me a joke about %s.", topic);
            response = chatClient.prompt().user(prompt).call().chatResponse();
        } catch (RuntimeException e) {
            observation.lowCardinalityKeyValue(OUTCOME_KEY, "model_error");
            throw new JokeGenerationException("Model call failed", e);
        }
        Generation generation = response == null ? null : response.getResult();
        if (generation == null) {
            observation.lowCardinalityKeyValue(OUTCOME_KEY, "no_result");
            throw new JokeGenerationException("Model returned no result");
        }
        if (generation.getMetadata().getFinishReasonCategory() == FinishReasonCategory.TRUNCATED) {
            // A cut-off joke would look complete on screen but lack its punchline.
            observation.lowCardinalityKeyValue(OUTCOME_KEY, "truncated");
            throw new JokeGenerationException(
                    String.format("Model reply was cut off (%s)", generation.getMetadata().getFinishReason()));
        }
        String joke = clean(generation.getOutput().getText());
        if (joke.isEmpty()) {
            observation.lowCardinalityKeyValue(OUTCOME_KEY, "empty");
            throw new JokeGenerationException("Model returned an empty joke");
        }
        return joke;
    }

    private static String clean(String content) {
        if (content == null) {
            return "";
        }
        String text = content.strip();
        if (text.length() >= 2 && isQuotePair(text.charAt(0), text.charAt(text.length() - 1))) {
            String inner = text.substring(1, text.length() - 1);
            // Only unwrap a single quoted joke; dialogue like "A." "B." must keep its
            // quotes.
            if (inner.indexOf('"') < 0 && inner.indexOf(LEFT_QUOTE) < 0 && inner.indexOf(RIGHT_QUOTE) < 0) {
                text = inner.strip();
            }
        }
        return text;
    }

    private static final char LEFT_QUOTE = '“';
    private static final char RIGHT_QUOTE = '”';

    private static boolean isQuotePair(char open, char close) {
        return (open == '"' && close == '"') || (open == LEFT_QUOTE && close == RIGHT_QUOTE);
    }
}
