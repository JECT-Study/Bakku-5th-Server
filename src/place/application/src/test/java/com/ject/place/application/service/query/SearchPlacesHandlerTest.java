package com.ject.place.application.service.query;

import com.ject.place.application.dto.PlaceResult;
import com.ject.place.application.dto.query.SearchPlacesQuery;
import com.ject.place.application.port.AddressGeocoder;
import com.ject.place.application.port.PlaceSearcher;
import com.ject.place.domain.exception.PlaceSearchUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SearchPlacesHandlerTest {

    private static final PlaceResult SHOP = new PlaceResult("스타벅스 강남대로점", "카페,디저트>카페",
            "서울특별시 강남구 역삼동 858", "서울특별시 강남구 강남대로 396", 37.4979517, 127.0276988);
    private static final PlaceResult ADDRESS = new PlaceResult("서울특별시 강남구 강남대로 396", null,
            "서울특별시 강남구 역삼동 858", "서울특별시 강남구 강남대로 396", 37.4979500, 127.0276900);

    @Test
    @DisplayName("지역 검색 결과가 있으면 그대로 주고 주소 검색은 하지 않는다")
    void search_localFound() {
        // given
        FakePlaceSearcher searcher = new FakePlaceSearcher(List.of(SHOP));
        FakeAddressGeocoder geocoder = new FakeAddressGeocoder(List.of(ADDRESS));
        SearchPlacesHandler handler = new SearchPlacesHandler(searcher, geocoder);

        // when
        List<PlaceResult> places = handler.handle(new SearchPlacesQuery("  강남역 "));

        // then
        assertEquals("강남역", searcher.received);
        assertNull(geocoder.received);
        assertEquals(List.of(SHOP), places);
    }

    @Test
    @DisplayName("지역 검색 결과가 없으면 검색어 앞뒤 공백을 빼고 주소 검색 결과를 준다")
    void search_localEmpty() {
        // given
        FakeAddressGeocoder geocoder = new FakeAddressGeocoder(List.of(ADDRESS));
        SearchPlacesHandler handler = new SearchPlacesHandler(new FakePlaceSearcher(List.of()), geocoder);

        // when
        List<PlaceResult> places = handler.handle(new SearchPlacesQuery("  강남대로 396 "));

        // then
        assertEquals("강남대로 396", geocoder.received);
        assertEquals(List.of(ADDRESS), places);
    }

    @Test
    @DisplayName("지역 검색이 실패하면 주소 검색 결과를 준다")
    void search_localFails() {
        // given
        SearchPlacesHandler handler = new SearchPlacesHandler(
                new FakePlaceSearcher(null), new FakeAddressGeocoder(List.of(ADDRESS)));

        // when
        List<PlaceResult> places = handler.handle(new SearchPlacesQuery("강남대로 396"));

        // then
        assertEquals(List.of(ADDRESS), places);
    }

    @Test
    @DisplayName("지역 검색 결과가 없고 주소 검색이 실패하면 빈 목록을 준다")
    void search_localEmptyGeocodeFails() {
        // given
        SearchPlacesHandler handler = new SearchPlacesHandler(
                new FakePlaceSearcher(List.of()), new FakeAddressGeocoder(null));

        // when
        List<PlaceResult> places = handler.handle(new SearchPlacesQuery("강남역"));

        // then
        assertEquals(List.of(), places);
    }

    @Test
    @DisplayName("두 곳 모두 실패하면 PLACE_001")
    void search_bothFail() {
        // given
        SearchPlacesHandler handler = new SearchPlacesHandler(new FakePlaceSearcher(null), new FakeAddressGeocoder(null));

        // when & then
        assertThrows(PlaceSearchUnavailableException.class, () -> handler.handle(new SearchPlacesQuery("강남역")));
    }

    private static class FakePlaceSearcher implements PlaceSearcher {

        private final List<PlaceResult> results;
        private String received;

        FakePlaceSearcher(List<PlaceResult> results) {
            this.results = results;
        }

        @Override
        public List<PlaceResult> search(String query) {
            received = query;
            if (results == null) {
                throw new PlaceSearchUnavailableException(new RuntimeException("local"));
            }
            return results;
        }
    }

    private static class FakeAddressGeocoder implements AddressGeocoder {

        private final List<PlaceResult> results;
        private String received;

        FakeAddressGeocoder(List<PlaceResult> results) {
            this.results = results;
        }

        @Override
        public List<PlaceResult> geocode(String query) {
            received = query;
            if (results == null) {
                throw new PlaceSearchUnavailableException(new RuntimeException("geocode"));
            }
            return results;
        }
    }
}
