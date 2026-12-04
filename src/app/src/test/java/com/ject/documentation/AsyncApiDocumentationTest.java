package com.ject.documentation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

    @Test
    @Tag("200-chat-message-send")
    @Tag("AC:200-chat-message-send:AC-11")
    void documentsImplementedMessageSendScopeInSourceAndGeneratedUi() throws Exception {
        String source = mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertSectionStatus(source, "chatMessageCommand:", "readPositionCommand:", "implemented");
        assertSectionStatus(source, "chatCommandErrors:", "operations:", "implemented");
        assertSectionStatus(source, "receiveChatMessageCommand:", "receiveReadPositionCommand:", "implemented");
        assertSectionStatus(source, "sendChatCommandErrors:", "components:", "implemented");

        String generatedUi = mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(generatedUi.contains("receiveChatMessageCommand"));
        assertTrue(generatedUi.contains("\"x-implementation-status\": \"implemented\""));
    }

    @Test
    @Tag("204-chat-card-system-message-realtime-publish")
    @Tag("AC:204-chat-card-system-message-realtime-publish:AC-9")
    void documentsImplementedServerMessageCreateAndUpdateScope() throws Exception {
        String source = mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(source.contains("messageCreatedEvent"));
        assertTrue(source.contains("messageUpdatedEvent"));
        assertTrue(source.contains("readPositionUpdatedEvent"));

        String generatedUi = mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(generatedUi.contains("messageUpdatedEvent"));
        assertTrue(generatedUi.contains("MESSAGE_UPDATED"));
    }

    @Test
    @Tag("210-chat-room-state-realtime-sync")
    @Tag("AC:210-chat-room-state-realtime-sync:AC-10")
    void documentsImplementedRoomStateScopeWithoutClaimingExcludedCauses() throws Exception {
        String source = mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertSectionStatus(source, "roomEvents:", "userChatEvents:", "partial");
        assertSectionStatus(source, "userChatEvents:", "chatCommandErrors:", "partial");
        assertSectionStatus(source, "sendRoomEvents:", "sendUserChatEvents:", "partial");
        assertSectionStatus(source, "sendUserChatEvents:", "sendChatCommandErrors:", "partial");
        assertTrue(source.contains("notificationChanged"));
        assertTrue(source.contains("participantStatusChanged"));
        assertTrue(source.contains("roomRemovedEvent(MEMBER_LEFT)"));

        String generatedUi = mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(generatedUi.contains("notificationChanged"));
        assertTrue(generatedUi.contains("participantStatusChanged"));
        assertTrue(generatedUi.contains("roomRemovedEvent(MEMBER_LEFT)"));
    }

    @Test
    @Tag("AC:277-room-state-updated:AC-8")
    void documentsRoomStateUpdateReasonsInSourceAndGeneratedUi() throws Exception {
        String source = mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(source.contains("appointmentChanged"));
        assertTrue(source.contains("exchangeStateChanged"));
        assertTrue(source.contains("postUpdated"));

        String generatedUi = mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(generatedUi.contains("appointmentChanged"));
        assertTrue(generatedUi.contains("exchangeStateChanged"));
        assertTrue(generatedUi.contains("postUpdated"));
    }

    @Test
    void documentsReconnectTokenSessionAndDeduplicationBoundaries() throws Exception {
        String source = mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(source.contains("x-token-expiry-policy: validate-on-connect"));
        assertTrue(source.contains("x-user-destination-scope: principal-all-active-sessions"));
        assertTrue(source.contains("x-duplicate-subscription-policy: client-deduplicates-by-event-id"));
        assertTrue(source.contains("x-recovery-source: REST-CH-1-CH-2-CH-3"));

        String generatedUi = mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(generatedUi.contains("validate-on-connect"));
        assertTrue(generatedUi.contains("principal-all-active-sessions"));
        assertTrue(generatedUi.contains("client-deduplicates-by-event-id"));
        assertTrue(generatedUi.contains("REST-CH-1-CH-2-CH-3"));
    }

    @Test
    void documentsBidirectionalHeartbeatInSourceAndGeneratedUi() throws Exception {
        String source = mockMvc.perform(get("/asyncapi/chat-v1.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(source.contains("x-stomp-heartbeat: '10000,10000'"));
        assertTrue(source.contains("x-heartbeat-timeout-action: close-transport"));
        assertTrue(source.contains("x-heartbeat-recovery: reconnect-and-REST-CH-1-CH-2-CH-3"));

        String generatedUi = mockMvc.perform(get("/asyncapi/js/app.js"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(generatedUi.contains("\"x-stomp-heartbeat\": \"10000,10000\""));
        assertTrue(generatedUi.contains("close-transport"));
        assertTrue(generatedUi.contains("reconnect-and-REST-CH-1-CH-2-CH-3"));
    }

    private static void assertSectionStatus(
            String source, String sectionStart, String nextSectionStart, String expectedStatus) {
        int startIndex = source.indexOf(sectionStart);
        int endIndex = source.indexOf(nextSectionStart, startIndex + sectionStart.length());
        assertTrue(startIndex >= 0 && endIndex > startIndex, sectionStart + " 문서 구간이 없다");
        String section = source.substring(startIndex, endIndex);
        assertTrue(section.contains("x-implementation-status: " + expectedStatus),
                sectionStart + " 구현 상태가 " + expectedStatus + "가 아니다");
    }

    @SpringBootConfiguration
    @ImportAutoConfiguration(WebMvcAutoConfiguration.class)
    static class TestApplication {
    }
}
