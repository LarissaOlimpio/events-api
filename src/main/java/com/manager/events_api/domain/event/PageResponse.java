package com.manager.events_api.domain.event;

import java.util.List;

public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages, boolean last) { }
