package com.ject.place.application.port;

import com.ject.place.application.dto.PlaceResult;

import java.util.List;

public interface PlaceSearcher {

    List<PlaceResult> search(String query);
}
