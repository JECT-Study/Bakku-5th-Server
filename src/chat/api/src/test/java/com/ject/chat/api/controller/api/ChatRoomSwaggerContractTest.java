package com.ject.chat.api.controller.api;

import com.ject.chat.api.dto.response.LeaveChatRoomResponse;
import com.ject.chat.api.dto.response.ChatRoomResponse;
import com.ject.chat.api.dto.response.NoShowSummaryResponse;
import com.ject.common.web.auth.LoginMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatRoomSwaggerContractTest {

    @Test
    @Tag("185-chatroom-exit-api")
    @Tag("AC:185-chatroom-exit-api:AC-9")
    @DisplayName("CH-7 Swagger는 로그인 회원을 숨기고 실제 처리 결과 필드를 설명한다")
    void leaveChatRoom_documentsAuthenticationAndResultFields() throws Exception {
        Method method = ChatRoomApi.class.getDeclaredMethod("leaveChatRoom", Long.class, Long.class);
        java.lang.reflect.Parameter memberIdParameter = method.getParameters()[0];
        Parameter swaggerParameter = memberIdParameter.getAnnotation(Parameter.class);
        Operation operation = method.getAnnotation(Operation.class);

        assertAll(
                () -> assertNotNull(memberIdParameter.getAnnotation(LoginMember.class)),
                () -> assertTrue(swaggerParameter != null && swaggerParameter.hidden()),
                () -> assertTrue(operation.description().contains("leaveImpact")),
                () -> assertTrue(operation.description().contains("실제"))
        );

        assertAll(Arrays.stream(LeaveChatRoomResponse.class.getRecordComponents())
                .map(this::schemaDescriptionIsPresent));
        assertAll(
                () -> assertTrue(schemaDescription("chatRoomId").contains("채팅방 ID")),
                () -> assertTrue(schemaDescription("appointmentCanceled").contains("실제로 취소")),
                () -> assertTrue(schemaDescription("penaltyApplied").contains("이번 출시 범위에서는 항상 false"))
        );
    }

    @Test
    @DisplayName("CH-2 Swagger는 본인 이용 상태와 노쇼 하위 필드를 설명한다")
    void chatRoom_documentsMemberUsageStatusFields() throws Exception {
        assertAll(Arrays.stream(ChatRoomResponse.class.getRecordComponents())
                .map(component -> schemaDescriptionIsPresent(ChatRoomResponse.class, component)));
        assertAll(Arrays.stream(NoShowSummaryResponse.class.getRecordComponents())
                .map(component -> schemaDescriptionIsPresent(NoShowSummaryResponse.class, component)));
        assertTrue(schemaDescription(ChatRoomResponse.class, "noShow").contains("내 노쇼"));
        assertTrue(schemaDescription(ChatRoomResponse.class, "warningCount").contains("경고"));
        assertTrue(schemaDescription(ChatRoomResponse.class, "restrictedUntil").contains("제한"));
    }

    private org.junit.jupiter.api.function.Executable schemaDescriptionIsPresent(RecordComponent component) {
        return schemaDescriptionIsPresent(LeaveChatRoomResponse.class, component);
    }

    private org.junit.jupiter.api.function.Executable schemaDescriptionIsPresent(Class<?> responseType,
                                                                                  RecordComponent component) {
        return () -> {
            Schema schema = component.getAccessor().getAnnotation(Schema.class);
            assertTrue(schema != null && !schema.description().isBlank(),
                    () -> component.getName() + " 응답 필드 설명이 비어 있다");
        };
    }

    private String schemaDescription(String componentName) throws NoSuchMethodException {
        return schemaDescription(LeaveChatRoomResponse.class, componentName);
    }

    private String schemaDescription(Class<?> responseType, String componentName) throws NoSuchMethodException {
        Schema schema = responseType.getDeclaredMethod(componentName).getAnnotation(Schema.class);
        assertNotNull(schema);
        return schema.description();
    }
}
