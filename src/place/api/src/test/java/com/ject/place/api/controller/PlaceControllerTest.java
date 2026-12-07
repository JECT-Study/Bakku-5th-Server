package com.ject.place.api.controller;

import com.ject.common.core.cqrs.query.Query;
import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.place.api.exception.PlaceExceptionHandler;
import com.ject.place.application.dto.PlaceResult;
import com.ject.place.application.dto.query.SearchPlacesQuery;
import com.ject.place.domain.exception.PlaceSearchUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlaceControllerTest {

    private final FakeQueryBus queryBus = new FakeQueryBus();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new PlaceController(queryBus))
                .setControllerAdvice(new PlaceExceptionHandler())
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .build();
    }

    @Test
    @DisplayName("검색어로 찾은 장소의 이름 · 분류 · 주소 · 좌표를 준다")
    void searchPlaces_returnsPlaces() throws Exception {
        // given
        queryBus.result = List.of(new PlaceResult("강남역 2호선", "교통,수송>지하철,전철",
                "서울특별시 강남구 역삼동 858", null, 37.4979517, 127.0276988));

        // when & then
        mockMvc.perform(get("/api/v1/places/search").param("query", "강남역"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.places[0].name").value("강남역 2호선"))
                .andExpect(jsonPath("$.data.places[0].category").value("교통,수송>지하철,전철"))
                .andExpect(jsonPath("$.data.places[0].address").value("서울특별시 강남구 역삼동 858"))
                .andExpect(jsonPath("$.data.places[0].roadAddress").isEmpty())
                .andExpect(jsonPath("$.data.places[0].lat").value(37.4979517))
                .andExpect(jsonPath("$.data.places[0].lng").value(127.0276988));
        assertEquals(new SearchPlacesQuery("강남역"), queryBus.received);
    }

    @Test
    @DisplayName("맞는 장소가 없으면 빈 배열")
    void searchPlaces_empty() throws Exception {
        mockMvc.perform(get("/api/v1/places/search").param("query", "없는장소"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.places").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"강", "   ", "가나다라마바사아자차카타파하가나다라마바사아자차카타파하가나다"})
    @DisplayName("검색어가 2~30자가 아니면 COMMON_001")
    void searchPlaces_invalidQuery(String query) throws Exception {
        mockMvc.perform(get("/api/v1/places/search").param("query", query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("검색어가 없으면 COMMON_001")
    void searchPlaces_missingQuery() throws Exception {
        mockMvc.perform(get("/api/v1/places/search"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("네이버 검색에 실패하면 502와 PLACE_001")
    void searchPlaces_unavailable() throws Exception {
        // given
        queryBus.failure = new PlaceSearchUnavailableException(new RuntimeException("timeout"));

        // when & then
        mockMvc.perform(get("/api/v1/places/search").param("query", "강남역"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("PLACE_001"));
    }

    static class FakeQueryBus implements QueryBus {

        List<PlaceResult> result = List.of();
        RuntimeException failure;
        Query<?> received;

        @Override
        @SuppressWarnings("unchecked")
        public <R> R send(Query<R> query) {
            received = query;
            if (failure != null) {
                throw failure;
            }
            return (R) result;
        }
    }
}
