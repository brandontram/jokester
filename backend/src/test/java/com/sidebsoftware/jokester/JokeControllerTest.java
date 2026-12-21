package com.sidebsoftware.jokester;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(JokeController.class)
class JokeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JokeService jokeService;

    @MockitoBean
    private JokeRatingService jokeRatingService;

    @Test
    void returnsJoke() throws Exception {
        when(jokeService.tellJoke("cats")).thenReturn("A joke.");

        mockMvc.perform(get("/api/joke").param("topic", "cats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joke").value("A joke."));
    }

    @Test
    void generationFailureIs502() throws Exception {
        when(jokeService.tellJoke("cats")).thenThrow(new JokeGenerationException("Model returned an empty joke"));

        mockMvc.perform(get("/api/joke").param("topic", "cats"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Couldn't come up with a joke right now. Please try again."));
    }

    @Test
    void stripsWhitespaceAroundTopic() throws Exception {
        when(jokeService.tellJoke("cats")).thenReturn("A joke.");

        mockMvc.perform(get("/api/joke").param("topic", "  cats "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joke").value("A joke."));
    }

    @Test
    void acceptsTopicAtMaxLength() throws Exception {
        String topic = "a".repeat(100);
        when(jokeService.tellJoke(topic)).thenReturn("A joke.");

        mockMvc.perform(get("/api/joke").param("topic", topic))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joke").value("A joke."));
    }

    @Test
    void missingTopicIs400() throws Exception {
        assertInvalidTopic(get("/api/joke"));
    }

    @Test
    void blankTopicIs400() throws Exception {
        assertInvalidTopic(get("/api/joke").param("topic", "   "));
    }

    @Test
    void tooLongTopicIs400() throws Exception {
        assertInvalidTopic(get("/api/joke").param("topic", "a".repeat(101)));
    }

    @Test
    void recordsRating() throws Exception {
        mockMvc.perform(rating("{\"rating\": \"up\"}"))
                .andExpect(status().isNoContent());

        verify(jokeRatingService).rate("up");
    }

    @Test
    void unknownRatingIs400() throws Exception {
        doThrow(new InvalidRatingException("Bad rating.")).when(jokeRatingService).rate("sideways");

        mockMvc.perform(rating("{\"rating\": \"sideways\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad rating."));
    }

    @Test
    void missingRatingIs400() throws Exception {
        doThrow(new InvalidRatingException("Bad rating.")).when(jokeRatingService).rate(null);

        mockMvc.perform(rating("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad rating."));
    }

    private static MockHttpServletRequestBuilder rating(String json) {
        return post("/api/joke/rating").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private void assertInvalidTopic(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Please provide a topic of 1 to 100 characters."));
        verifyNoInteractions(jokeService);
    }
}
