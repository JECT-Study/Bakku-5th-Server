package com.ject.place.infrastructure.ncp;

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

class NcpAddressGeocoderTest {

    private static final String BULJEONG_URL = "https://maps.apigw.ntruss.com/map-geocode/v2/geocode"
            + "?query=%EB%B6%88%EC%A0%95%EB%A1%9C%206&count=5";

    private MockRestServiceServer server;
    private NcpAddressGeocoder geocoder;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        geocoder = new NcpAddressGeocoder(builder.build(), new NaverCloudMapsProperties("client-id", "client-secret"));
    }

    @Test
    @DisplayName("도로명 주소를 이름으로, x · y를 경도 · 위도로 바꾸고 분류는 비운다")
    void geocode() {
        // given
        respond("""
                {"status":"OK","meta":{"totalCount":1,"page":1,"count":1},"addresses":[{
                  "roadAddress":"경기도 성남시 분당구 불정로 6 NAVER그린팩토리",
                  "jibunAddress":"경기도 성남시 분당구 정자동 178-1 NAVER그린팩토리",
                  "englishAddress":"6, Buljeong-ro, Bundang-gu, Seongnam-si, Gyeonggi-do, Republic of Korea",
                  "addressElements":[],"x":"127.1054328","y":"37.3595963","distance":0.0}],
                 "errorMessage":""}
                """);

        // when
        List<PlaceResult> places = geocoder.geocode("불정로 6");

        // then
        assertEquals(List.of(new PlaceResult("경기도 성남시 분당구 불정로 6 NAVER그린팩토리", null,
                "경기도 성남시 분당구 정자동 178-1 NAVER그린팩토리", "경기도 성남시 분당구 불정로 6 NAVER그린팩토리",
                37.3595963, 127.1054328)), places);
        server.verify();
    }

    @Test
    @DisplayName("도로명 주소가 없으면 지번 주소를 이름으로 쓴다")
    void geocode_noRoadAddress() {
        // given
        respond("""
                {"status":"OK","addresses":[{"roadAddress":"","jibunAddress":"경기도 성남시 분당구 정자동 178-1",
                  "x":"127.1054328","y":"37.3595963"}]}
                """);

        // when
        PlaceResult place = geocoder.geocode("불정로 6").get(0);

        // then
        assertEquals("경기도 성남시 분당구 정자동 178-1", place.name());
        assertNull(place.roadAddress());
    }

    @Test
    @DisplayName("주소나 좌표가 없는 결과는 뺀다")
    void geocode_skipsInvalid() {
        // given
        respond("""
                {"status":"OK","addresses":[
                  {"roadAddress":"","jibunAddress":"","x":"127.1054328","y":"37.3595963"},
                  {"roadAddress":"경기도 성남시 분당구 불정로 6","jibunAddress":"","x":"","y":"37.3595963"},
                  {"roadAddress":"경기도 성남시 분당구 불정로 6","jibunAddress":"","x":"127.1054328","y":"37.3595963"}]}
                """);

        // when
        List<PlaceResult> places = geocoder.geocode("불정로 6");

        // then
        assertEquals(1, places.size());
    }

    @Test
    @DisplayName("결과가 없으면 빈 목록")
    void geocode_empty() {
        // given
        respond("{\"status\":\"OK\",\"meta\":{\"totalCount\":0,\"page\":1,\"count\":0},\"addresses\":[]}");

        // when & then
        assertTrue(geocoder.geocode("불정로 6").isEmpty());
    }

    @Test
    @DisplayName("status가 OK가 아니면 PLACE_001")
    void geocode_notOk() {
        // given
        respond("{\"status\":\"INVALID_REQUEST\",\"addresses\":[]}");

        // when & then
        assertThrows(PlaceSearchUnavailableException.class, () -> geocoder.geocode("불정로 6"));
    }

    @Test
    @DisplayName("키가 틀려 거절되면(401) PLACE_001")
    void geocode_unauthorized() {
        // given
        server.expect(requestTo(BULJEONG_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        // when & then
        assertThrows(PlaceSearchUnavailableException.class, () -> geocoder.geocode("불정로 6"));
    }

    private void respond(String body) {
        server.expect(requestTo(BULJEONG_URL))
                .andExpect(header("x-ncp-apigw-api-key-id", "client-id"))
                .andExpect(header("x-ncp-apigw-api-key", "client-secret"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }
}
