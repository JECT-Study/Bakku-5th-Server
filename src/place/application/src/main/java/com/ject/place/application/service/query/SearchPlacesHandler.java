package com.ject.place.application.service.query;

import com.ject.common.core.cqrs.query.QueryHandler;
import com.ject.place.application.dto.PlaceResult;
import com.ject.place.application.dto.query.SearchPlacesQuery;
import com.ject.place.application.port.AddressGeocoder;
import com.ject.place.application.port.PlaceSearcher;
import com.ject.place.domain.exception.PlaceSearchUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchPlacesHandler implements QueryHandler<SearchPlacesQuery, List<PlaceResult>> {

    private final PlaceSearcher placeSearcher;
    private final AddressGeocoder addressGeocoder;

    @Override
    public List<PlaceResult> handle(SearchPlacesQuery query) {
        String keyword = query.query().strip();
        boolean localFailed = false;
        try {
            List<PlaceResult> places = placeSearcher.search(keyword);
            if (!places.isEmpty()) {
                return places;
            }
        } catch (PlaceSearchUnavailableException e) {
            localFailed = true;
        }
        try {
            return addressGeocoder.geocode(keyword);
        } catch (PlaceSearchUnavailableException e) {
            if (localFailed) {
                throw e;
            }
            return List.of();
        }
    }
}
