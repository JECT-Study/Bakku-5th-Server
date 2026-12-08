package com.ject.place.infrastructure.naver;

import com.ject.place.application.dto.PlaceResult;
import com.ject.place.application.port.PlaceSearcher;
import com.ject.place.domain.exception.PlaceSearchUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Component
public class NaverPlaceSearcher implements PlaceSearcher {

    private static final Logger log = LoggerFactory.getLogger(NaverPlaceSearcher.class);
    private static final String LOCAL_SEARCH_URL = "https://naverapihub.apigw.ntruss.com/search/v1/local";
    private static final int DISPLAY = 5;
    private static final double COORDINATE_SCALE = 10_000_000.0;
    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    private final RestClient restClient;
    private final NaverSearchProperties properties;

    public NaverPlaceSearcher(RestClient placeRestClient, NaverSearchProperties properties) {
        JacksonJsonHttpMessageConverter converter = new JacksonJsonHttpMessageConverter();
        converter.setSupportedMediaTypes(List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN));
        this.restClient = placeRestClient.mutate()
                .messageConverters(converters -> converters.add(0, converter))
                .build();
        this.properties = properties;
    }

    @Override
    public List<PlaceResult> search(String query) {
        LocalSearchResponse response = request(query);
        if (response == null || response.items() == null) {
            return List.of();
        }
        return response.items().stream()
                .map(NaverPlaceSearcher::toResult)
                .filter(Objects::nonNull)
                .toList();
    }

    private LocalSearchResponse request(String query) {
        URI uri = UriComponentsBuilder.fromUriString(LOCAL_SEARCH_URL)
                .queryParam("query", query)
                .queryParam("display", DISPLAY)
                .queryParam("sort", "random")
                .encode()
                .build()
                .toUri();
        try {
            return restClient.get()
                    .uri(uri)
                    .header("X-NCP-APIGW-API-KEY-ID", properties.clientId())
                    .header("X-NCP-APIGW-API-KEY", properties.clientSecret())
                    .retrieve()
                    .body(LocalSearchResponse.class);
        } catch (RestClientException e) {
            log.error("네이버 지역 검색 실패", e);
            throw new PlaceSearchUnavailableException(e);
        }
    }

    private static PlaceResult toResult(Item item) {
        Double lat = coordinateOf(item.mapy());
        Double lng = coordinateOf(item.mapx());
        if (lat == null || lng == null) {
            log.warn("좌표를 읽지 못한 장소 제외 title={} mapx={} mapy={}", item.title(), item.mapx(), item.mapy());
            return null;
        }
        return new PlaceResult(clean(item.title()), clean(item.category()), clean(item.address()),
                clean(item.roadAddress()), lat, lng);
    }

    private static Double coordinateOf(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim()) / COORDINATE_SCALE;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String text = HtmlUtils.htmlUnescape(TAG.matcher(value).replaceAll("")).trim();
        return text.isEmpty() ? null : text;
    }

    record LocalSearchResponse(List<Item> items) {
    }

    record Item(String title, String category, String address, String roadAddress, String mapx, String mapy) {
    }
}
