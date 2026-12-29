package com.shashwath.busbooking.dto;

import java.util.List;
import org.springframework.data.domain.Page;

// Its own format, because the JSON of Spring's Page is not guaranteed to stay the same.
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
