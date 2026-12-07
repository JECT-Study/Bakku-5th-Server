package com.ject.place.application.dto.query;

import com.ject.common.core.cqrs.query.Query;
import com.ject.place.application.dto.PlaceResult;

import java.util.List;

public record SearchPlacesQuery(String query) implements Query<List<PlaceResult>> {
}
