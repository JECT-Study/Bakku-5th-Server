package com.ject.place.infrastructure.ncp;

import com.ject.place.application.dto.PlaceResult;
import com.ject.place.application.port.AddressGeocoder;
import com.ject.place.domain.exception.PlaceSearchUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Objects;

@Component
public class NcpAddressGeocoder implements AddressGeocoder {

    private static final Logger log = LoggerFactory.getLogger(NcpAddressGeocoder.class);
    private static final String GEOCODE_URL = "https://maps.apigw.ntruss.com/map-geocode/v2/geocode";
    private static final int COUNT = 5;
    private static final String OK = "OK";

    private final RestClient restClient;
    private final NaverCloudMapsProperties properties;

    public NcpAddressGeocoder(RestClient placeRestClient, NaverCloudMapsProperties properties) {
        this.restClient = placeRestClient;
        this.properties = properties;
    }

    @Override
    public List<PlaceResult> geocode(String query) {
        GeocodeResponse response = request(query);
        if (response == null || !OK.equals(response.status())) {
            String status = response == null ? null : response.status();
            log.error("NCP Geocoding 실패 status={}", status);
            throw new PlaceSearchUnavailableException(new IllegalStateException("Geocoding status=" + status));
        }
        if (response.addresses() == null) {
            return List.of();
        }
        return response.addresses().stream()
                .map(NcpAddressGeocoder::toResult)
                .filter(Objects::nonNull)
                .toList();
    }

    private GeocodeResponse request(String query) {
        URI uri = UriComponentsBuilder.fromUriString(GEOCODE_URL)
                .queryParam("query", query)
                .queryParam("count", COUNT)
                .encode()
                .build()
                .toUri();
        try {
            return restClient.get()
                    .uri(uri)
                    .header("x-ncp-apigw-api-key-id", properties.clientId())
                    .header("x-ncp-apigw-api-key", properties.clientSecret())
                    .retrieve()
                    .body(GeocodeResponse.class);
        } catch (RestClientException e) {
            log.error("NCP Geocoding 실패", e);
            throw new PlaceSearchUnavailableException(e);
        }
    }

    private static PlaceResult toResult(Address address) {
        String roadAddress = blankToNull(address.roadAddress());
        String jibunAddress = blankToNull(address.jibunAddress());
        Double lat = coordinateOf(address.y());
        Double lng = coordinateOf(address.x());
        if ((roadAddress == null && jibunAddress == null) || lat == null || lng == null) {
            return null;
        }
        String name = roadAddress != null ? roadAddress : jibunAddress;
        return new PlaceResult(name, null, jibunAddress, roadAddress, lat, lng);
    }

    private static Double coordinateOf(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    record GeocodeResponse(String status, List<Address> addresses) {
    }

    record Address(String roadAddress, String jibunAddress, String x, String y) {
    }
}
