package com.sidebsoftware.jokester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatGenerationMetadata;
import org.springframework.ai.chat.metadata.FinishReasonCategory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

class JokeServiceTest {

    private static final String SYSTEM_PROMPT = "You are a comedian. Reply with exactly one short, clean, "
            + "family-friendly joke and nothing else: no preamble, no explanation, no surrounding quotation marks.\n";

    private static final String TOPIC = "cats";
    private static final String TOPIC_PROMPT = "Tell me a joke about cats.";

    private ChatClient.Builder builder;
    private ChatClient chatClient;
    private TestObservationRegistry observations;
    private JokeService service;

    @BeforeEach
    void setUp() {
        chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        builder = mock(ChatClient.Builder.class);
        when(builder.defaultSystem(anyString())).thenReturn(builder);
        when(builder.build()).thenReturn(chatClient);
        observations = TestObservationRegistry.create();
        service = new JokeService(builder, observations);
    }

    private void modelReplies(String content) {
        modelReplies(content, "end_turn", FinishReasonCategory.COMPLETED);
    }

    private void modelReplies(String content, String finishReason, FinishReasonCategory category) {
        ChatGenerationMetadata metadata = ChatGenerationMetadata.builder()
                .finishReason(finishReason)
                .finishReasonCategory(category)
                .build();
        when(chatClient.prompt().user(TOPIC_PROMPT).call().chatResponse()).thenReturn(response(content, metadata));
    }

    private static ChatResponse response(String content, ChatGenerationMetadata metadata) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content), metadata)));
    }

    private static ChatResponse completed(String content) {
        return response(content, ChatGenerationMetadata.builder()
                .finishReason("end_turn")
                .finishReasonCategory(FinishReasonCategory.COMPLETED)
                .build());
    }

    @Test
    void returnsJokeFromModel() {
        modelReplies("Why did the chicken cross the road? To get to the other side.");
        assertThat(service.tellJoke(TOPIC)).isEqualTo("Why did the chicken cross the road? To get to the other side.");
    }

    @Test
    void trimsWhitespace() {
        modelReplies("  A joke.\n");
        assertThat(service.tellJoke(TOPIC)).isEqualTo("A joke.");
    }

    @Test
    void stripsSurroundingStraightQuotes() {
        modelReplies("\"A joke.\"");
        assertThat(service.tellJoke(TOPIC)).isEqualTo("A joke.");
    }

    @Test
    void stripsSurroundingCurlyQuotes() {
        modelReplies(" “A joke.” ");
        assertThat(service.tellJoke(TOPIC)).isEqualTo("A joke.");
    }

    @Test
    void blankResponseThrows() {
        modelReplies("   ");
        assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
    }

    @Test
    void quotesOnlyResponseThrows() {
        modelReplies("\"\"");
        assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
    }

    @Test
    void nullContentThrows() {
        modelReplies(null);
        assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
    }

    @Test
    void nullChatResponseThrows() {
        when(chatClient.prompt().user(TOPIC_PROMPT).call().chatResponse()).thenReturn(null);
        assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
    }

    @Test
    void keepsQuotesInDialogueJoke() {
        String joke = "\"Doctor, I feel like a deck of cards.\" \"Sit down, I'll deal with you later.\"";
        modelReplies(joke);
        assertThat(service.tellJoke(TOPIC)).isEqualTo(joke);
    }

    @Test
    void keepsCurlyQuotesInDialogueJoke() {
        String joke = "\u201CDoctor, I feel like a deck of cards.\u201D \u201CSit down, I'll deal with you later.\u201D";
        modelReplies(joke);
        assertThat(service.tellJoke(TOPIC)).isEqualTo(joke);
    }

    @Test
    void truncatedReplyThrows() {
        modelReplies("Why did the chicken cross the", "max_tokens", FinishReasonCategory.TRUNCATED);
        assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
    }

    @Test
    void modelFailureIsWrapped() {
        RuntimeException boom = new RuntimeException("API down");
        when(chatClient.prompt().user(TOPIC_PROMPT).call().chatResponse()).thenThrow(boom);
        JokeGenerationException ex = assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
        assertThat(ex).hasCause(boom);
    }

    @Test
    void asksForAJokeAboutTheGivenTopic() {
        when(chatClient.prompt().user("Tell me a joke about space pirates.").call().chatResponse())
                .thenReturn(completed("A topical joke."));
        assertThat(service.tellJoke("space pirates")).isEqualTo("A topical joke.");
    }

    @Test
    void usesExactSystemPrompt() {
        verify(builder).defaultSystem(SYSTEM_PROMPT);
    }

    @Test
    void recordsSuccessAndTopicLength() {
        modelReplies("A joke.");
        service.tellJoke(TOPIC);
        TestObservationRegistryAssert.assertThat(observations)
                .hasSingleObservationThat()
                .hasNameEqualTo("jokester.joke.generate")
                .hasContextualNameEqualTo("generate joke")
                .hasLowCardinalityKeyValue("joke.outcome", "success")
                .hasHighCardinalityKeyValue("joke.topic.length", "4")
                .hasBeenStopped()
                .doesNotHaveError();
    }

    @Test
    void recordsModelError() {
        when(chatClient.prompt().user(TOPIC_PROMPT).call().chatResponse()).thenThrow(new RuntimeException("API down"));
        assertFailureRecorded("model_error");
    }

    @Test
    void recordsMissingResult() {
        when(chatClient.prompt().user(TOPIC_PROMPT).call().chatResponse()).thenReturn(null);
        assertFailureRecorded("no_result");
    }

    @Test
    void recordsTruncatedReply() {
        modelReplies("Why did the chicken cross the", "max_tokens", FinishReasonCategory.TRUNCATED);
        assertFailureRecorded("truncated");
    }

    @Test
    void recordsEmptyJoke() {
        modelReplies("   ");
        assertFailureRecorded("empty");
    }

    @Test
    void neverRecordsTheTopicText() {
        modelReplies("A joke.");
        service.tellJoke(TOPIC);
        TestObservationRegistryAssert.assertThat(observations)
                .hasSingleObservationThat()
                .satisfies(context -> assertThat(context.getAllKeyValues())
                        .extracting(KeyValue::getValue)
                        .noneMatch(value -> value.contains(TOPIC)));
    }

    private void assertFailureRecorded(String outcome) {
        JokeGenerationException ex = assertThrows(JokeGenerationException.class, () -> service.tellJoke(TOPIC));
        TestObservationRegistryAssert.assertThat(observations)
                .hasSingleObservationThat()
                .hasLowCardinalityKeyValue("joke.outcome", outcome)
                .hasBeenStopped()
                .hasError(ex);
    }
}
