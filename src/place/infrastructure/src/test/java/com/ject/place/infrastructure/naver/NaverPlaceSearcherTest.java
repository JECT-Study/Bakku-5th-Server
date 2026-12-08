package com.ject.place.infrastructure.naver;

import com.ject.place.application.dto.PlaceResult;
import com.ject.place.domain.exception.PlaceSearchUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NaverPlaceSearcherTest {

    private static final String GANGNAM_URL = "https://naverapihub.apigw.ntruss.com/search/v1/local"
            + "?query=%EA%B0%95%EB%82%A8%EC%97%AD&display=5&sort=random";
    private static final MediaType TEXT_PLAIN_UTF8 = MediaType.parseMediaType("text/plain;charset=UTF-8");

    private MockRestServiceServer server;
    private NaverPlaceSearcher searcher;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        searcher = new NaverPlaceSearcher(builder.build(), new NaverSearchProperties("client-id", "client-secret"));
    }

    @Test
    @DisplayName("이름의 강조 태그와 HTML 문자를 풀고, 좌표를 위도 · 경도로 바꾼다")
    void search() {
        // given
        respond("""
                {"total":1,"start":1,"display":1,"items":[{
                  "title":"<b>강남역</b> 2호선 &amp; 신분당선",
                  "link":"","category":"교통,수송>지하철,전철","description":"","telephone":"",
                  "address":"서울특별시 강남구 역삼동 858",
                  "roadAddress":"서울특별시 강남구 강남대로 396",
                  "mapx":"1270276988","mapy":"374979517"}]}
                """);

        // when
        List<PlaceResult> places = searcher.search("강남역");

        // then
        assertEquals(List.of(new PlaceResult("강남역 2호선 & 신분당선", "교통,수송>지하철,전철",
                "서울특별시 강남구 역삼동 858", "서울특별시 강남구 강남대로 396", 37.4979517, 127.0276988)), places);
        server.verify();
    }

    @Test
    @DisplayName("빈 분류 · 주소는 null로 준다")
    void search_blankValuesToNull() {
        // given
        respond("""
                {"items":[{"title":"강남역","category":"","address":"서울특별시 강남구 역삼동 858",
                  "roadAddress":"","mapx":"1270276988","mapy":"374979517"}]}
                """);

        // when
        PlaceResult place = searcher.search("강남역").get(0);

        // then
        assertNull(place.category());
        assertNull(place.roadAddress());
    }

    @Test
    @DisplayName("좌표가 없거나 숫자가 아닌 장소는 뺀다")
    void search_skipsInvalidCoordinates() {
        // given
        respond("""
                {"items":[
                  {"title":"좌표 없음","address":"서울특별시 강남구 역삼동 1","mapx":"","mapy":"374979517"},
                  {"title":"강남역","address":"서울특별시 강남구 역삼동 858","mapx":"1270276988","mapy":"374979517"}]}
                """);

        // when
        List<PlaceResult> places = searcher.search("강남역");

        // then
        assertEquals(1, places.size());
        assertEquals("강남역", places.get(0).name());
    }

    @Test
    @DisplayName("결과가 없으면 빈 목록")
    void search_empty() {
        // given
        respond("{\"total\":0,\"start\":1,\"display\":0,\"items\":[]}");

        // when & then
        assertTrue(searcher.search("강남역").isEmpty());
    }

    @Test
    @DisplayName("네이버가 오류로 답하면 PLACE_001")
    void search_naverError() {
        // given
        server.expect(requestTo(GANGNAM_URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        // when & then
        assertThrows(PlaceSearchUnavailableException.class, () -> searcher.search("강남역"));
    }

    @Test
    @DisplayName("키가 틀려 거절되면(401) PLACE_001")
    void search_unauthorized() {
        // given
        server.expect(requestTo(GANGNAM_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        // when & then
        assertThrows(PlaceSearchUnavailableException.class, () -> searcher.search("강남역"));
    }

    private void respond(String body) {
        server.expect(requestTo(GANGNAM_URL))
                .andExpect(header("X-NCP-APIGW-API-KEY-ID", "client-id"))
                .andExpect(header("X-NCP-APIGW-API-KEY", "client-secret"))
                .andRespond(withSuccess(body, TEXT_PLAIN_UTF8));
    }
}
