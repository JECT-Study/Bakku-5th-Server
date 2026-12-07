package com.ject.place.application.port;

import com.ject.place.application.dto.PlaceResult;

import java.util.List;

public interface AddressGeocoder {

    List<PlaceResult> geocode(String query);
}
