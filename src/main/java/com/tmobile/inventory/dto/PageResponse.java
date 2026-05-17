package com.tmobile.inventory.dto;

import org.springframework.data.domain.Page;

import java.io.Serializable;
import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) implements Serializable {

    public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> mapper) {
        var items = page.stream().map(mapper).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
            page.getTotalElements(), page.getTotalPages());
    }
}
