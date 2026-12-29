package com.shashwath.busbooking.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

// The limits keep a single request from loading too much, and huge page numbers from overflowing the row offset.
public record PageQuery(
        @Min(0)
        @Max(10000)
        @Schema(defaultValue = "0", example = "0")
        Integer page,

        @Min(1)
        @Max(50)
        @Schema(defaultValue = "10", example = "10")
        Integer size) {

    public PageQuery {
        if (page == null) {
            page = 0;
        }
        if (size == null) {
            size = 10;
        }
    }
}
