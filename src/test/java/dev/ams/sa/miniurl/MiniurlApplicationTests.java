package dev.ams.sa.miniurl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import dev.ams.sa.miniurl.repository.ShortUrlRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class MiniurlApplicationTests {

    @Autowired
    WebApplicationContext context;
    @Autowired
    ShortUrlRepository repository;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        repository.deleteAll();
    }

    private String body(String alias, String expiry) {
        String aliasJson = alias == null ? "" : "\"alias\":\"" + alias + "\",";
        return "{" + aliasJson + "\"redirectUrl\":\"https://example.com/page\",\"expiry_at\":\"" + expiry + "\"}";
    }

    private String future() {
        return Instant.now().plus(1, ChronoUnit.DAYS).toString();
    }

    @Test
    void shortenGeneratesSixCharCodeAndRedirectCountsClicks() throws Exception {
        String response = mvc.perform(post("/shorten").contentType(MediaType.APPLICATION_JSON).content(body(null, future())))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();

        String code = response.replaceAll(".*\"shortCode\":\"([^\"]+)\".*", "$1");
        assertThat(code).matches("[A-Za-z0-9]{6}");

        mvc.perform(get("/" + code))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/page"));
        mvc.perform(get("/" + code)).andExpect(status().isFound());

        assertThat(repository.findByShortCodeAndDeletedFalse(code).orElseThrow().getClicks()).isEqualTo(2);
    }

    @Test
    void aliasIsUsedAndDuplicateIsRejected() throws Exception {
        mvc.perform(post("/shorten").contentType(MediaType.APPLICATION_JSON).content(body("myLink", future())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortUrl").value("http://localhost:8080/myLink"));
        mvc.perform(post("/shorten").contentType(MediaType.APPLICATION_JSON).content(body("myLink", future())))
                .andExpect(status().isConflict());
        // case-sensitive: a different case is a different code
        mvc.perform(get("/mylink")).andExpect(status().isNotFound());
    }

    @Test
    void expiredLinkIsSoftDeletedOnGet() throws Exception {
        var url = new dev.ams.sa.miniurl.entity.ShortUrl("old123", "https://example.com", Instant.now().minusSeconds(1));
        repository.save(url);

        mvc.perform(get("/old123")).andExpect(status().isNotFound());

        assertThat(repository.findById(url.getId()).orElseThrow().isDeleted()).isTrue();
    }

    @Test
    void invalidRequestIsRejected() throws Exception {
        mvc.perform(post("/shorten").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"redirectUrl\":\"not-a-url\",\"expiry_at\":\"" + future() + "\"}"))
                .andExpect(status().isBadRequest());
    }
}
