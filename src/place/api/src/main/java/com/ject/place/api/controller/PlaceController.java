package com.ject.place.api.controller;

import com.ject.common.core.cqrs.query.QueryBus;
import com.ject.common.web.response.ApiResponse;
import com.ject.place.api.controller.api.PlaceApi;
import com.ject.place.api.dto.response.PlaceResponse;
import com.ject.place.api.dto.response.PlaceSearchResponse;
import com.ject.place.application.dto.PlaceResult;
import com.ject.place.application.dto.query.SearchPlacesQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class PlaceController implements PlaceApi {

    private final QueryBus queryBus;

    @Override
    public ApiResponse<PlaceSearchResponse> searchPlaces(String query) {
        List<PlaceResult> places = queryBus.send(new SearchPlacesQuery(query));
        return ApiResponse.success(new PlaceSearchResponse(places.stream().map(PlaceResponse::from).toList()));
    }
}
