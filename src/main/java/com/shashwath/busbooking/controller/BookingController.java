package com.shashwath.busbooking.controller;

import com.shashwath.busbooking.dto.BookingHistoryRequest;
import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.CancelBookingRequest;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.dto.PageQuery;
import com.shashwath.busbooking.dto.PageResponse;
import com.shashwath.busbooking.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Bookings")
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @Operation(summary = "Books a held seat")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse confirm(@Valid @RequestBody CreateBookingRequest request) {
        return bookingService.confirm(request);
    }

    @Operation(summary = "Cancels a booking and frees its seat")
    @PostMapping("/{reference}/cancel")
    public BookingResponse cancel(@PathVariable String reference, @Valid @RequestBody CancelBookingRequest request) {
        return bookingService.cancel(reference, request);
    }

    // POST, because an email address must not end up in an address, where logs and the browser history keep it.
    @Operation(summary = "Lists the bookings of a passenger")
    @PostMapping("/search")
    public PageResponse<BookingResponse> history(
            @Valid @RequestBody BookingHistoryRequest request,
            @Valid @ParameterObject @ModelAttribute PageQuery query) {
        return bookingService.history(request, query);
    }
}
