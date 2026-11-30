package com.ject.documentation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AsyncApiDocumentationTest.TestApplication.class)
@AutoConfigureMockMvc
class AsyncApiDocumentationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void servesAsyncApiUiWithoutExternalAssetDependency() throws Exception {
        mockMvc.perform(get("/asyncapi/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bakku Chat WebSocket/STOMP API")))
                .andExpect(content().string(containsString("js/asyncapi-ui.min.js")))
                .andExpect(content().string(containsString("css/asyncapi.min.css")))
                .andExpect(content().string(not(containsString("cdn.jsdelivr.net"))))
                .andExpect(content().string(not(containsString("unpkg.com"))));
    }

    @Test
    void servesAsyncApiSourceDocument() throws Exception {
        mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("asyncapi: 3.1.0")))
                .andExpect(content().string(containsString("/app/chat-rooms/{chatRoomId}/messages")))
                .andExpect(content().string(containsString("/user/queue/chat-errors")));
    }

    @Test
    void servesBundledAsyncApiAssets() throws Exception {
        mockMvc.perform(get("/asyncapi/js/asyncapi-ui.min.js"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/asyncapi/css/asyncapi.min.css"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/asyncapi/css/global.min.css"))
                .andExpect(status().isOk());
    }

    @SpringBootConfiguration
    @ImportAutoConfiguration(WebMvcAutoConfiguration.class)
    static class TestApplication {
    }
}
