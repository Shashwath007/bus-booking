package com.shashwath.busbooking.controller;

import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shashwath.busbooking.dto.BookingHistoryRequest;
import com.shashwath.busbooking.dto.BookingResponse;
import com.shashwath.busbooking.dto.BusResponse;
import com.shashwath.busbooking.dto.CancelBookingRequest;
import com.shashwath.busbooking.dto.CreateBookingRequest;
import com.shashwath.busbooking.dto.PageQuery;
import com.shashwath.busbooking.dto.PageResponse;
import com.shashwath.busbooking.dto.RouteResponse;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.entity.BookingStatus;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.service.BookingService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BookingController.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookingService bookingService;

    @Test
    void confirmCleansTheInputAndReturns201() throws Exception {
        CreateBookingRequest cleaned = new CreateBookingRequest("token", "Asha Rao", "asha@example.com");
        TripResponse trip = new TripResponse(
                1L,
                new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                new RouteResponse(1L, "Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        when(bookingService.confirm(cleaned)).thenReturn(new BookingResponse(
                "K7MPX2RD", BookingStatus.CONFIRMED, "1A", trip, "Asha Rao", "asha@example.com",
                new BigDecimal("850.00"), Instant.parse("2030-01-01T04:30:00Z"), null));

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"holdToken":"token","passengerName":" Asha Rao ","email":" Asha@Example.com "}"""))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"reference":"K7MPX2RD","status":"CONFIRMED","seatNumber":"1A",
                         "trip":{"id":1,
                                 "bus":{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                                        "seatRows":10,"totalSeats":40},
                                 "route":{"id":1,"origin":"Mangalore","destination":"Bengaluru"},
                                 "departureTime":"2030-01-15T21:00:00","arrivalTime":"2030-01-16T05:30:00",
                                 "fare":850.00},
                         "passengerName":"Asha Rao","email":"asha@example.com","fare":850.00,
                         "createdAt":"2030-01-01T04:30:00Z","cancelledAt":null}""", JsonCompareMode.STRICT));

        verify(bookingService).confirm(cleaned);
    }

    @Test
    void invalidFieldsReturn400() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"holdToken":"","passengerName":"","email":"abc"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(
                        contains("email", "holdToken", "passengerName")));
    }

    @Test
    void conflictReturns409() throws Exception {
        when(bookingService.confirm(any()))
                .thenThrow(new ConflictException("Your hold has ended. Please choose a seat again."));

        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"holdToken":"token","passengerName":"Asha Rao","email":"asha@example.com"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Your hold has ended. Please choose a seat again."));
    }

    @Test
    void cancelCleansTheEmailAndReturns200() throws Exception {
        CancelBookingRequest cleaned = new CancelBookingRequest("asha@example.com");
        TripResponse trip = new TripResponse(
                1L,
                new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                new RouteResponse(1L, "Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        when(bookingService.cancel("K7MPX2RD", cleaned)).thenReturn(new BookingResponse(
                "K7MPX2RD", BookingStatus.CANCELLED, "1A", trip, "Asha Rao", "asha@example.com",
                new BigDecimal("850.00"), Instant.parse("2030-01-01T04:30:00Z"),
                Instant.parse("2030-01-02T06:00:00Z")));

        mockMvc.perform(post("/api/bookings/K7MPX2RD/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":" Asha@Example.com "}"""))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"reference":"K7MPX2RD","status":"CANCELLED","seatNumber":"1A",
                         "trip":{"id":1,
                                 "bus":{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                                        "seatRows":10,"totalSeats":40},
                                 "route":{"id":1,"origin":"Mangalore","destination":"Bengaluru"},
                                 "departureTime":"2030-01-15T21:00:00","arrivalTime":"2030-01-16T05:30:00",
                                 "fare":850.00},
                         "passengerName":"Asha Rao","email":"asha@example.com","fare":850.00,
                         "createdAt":"2030-01-01T04:30:00Z",
                         "cancelledAt":"2030-01-02T06:00:00Z"}""", JsonCompareMode.STRICT));

        verify(bookingService).cancel("K7MPX2RD", cleaned);
    }

    @Test
    void cancelWithAnInvalidEmailReturns400() throws Exception {
        mockMvc.perform(post("/api/bookings/K7MPX2RD/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"abc"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(contains("email")));
    }

    @Test
    void cancelOfAnUnknownBookingReturns404() throws Exception {
        when(bookingService.cancel(any(), any()))
                .thenThrow(new NotFoundException("There is no booking with this reference and email"));

        mockMvc.perform(post("/api/bookings/K7MPX2RD/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"asha@example.com"}"""))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("There is no booking with this reference and email"));
    }

    @Test
    void historyCleansTheInputAndUsesTheFirstPage() throws Exception {
        BookingHistoryRequest cleaned = new BookingHistoryRequest("K7MPX2RD", "asha@example.com");
        PageQuery firstPage = new PageQuery(0, 10);
        TripResponse trip = new TripResponse(
                1L,
                new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                new RouteResponse(1L, "Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        BookingResponse booking = new BookingResponse(
                "K7MPX2RD", BookingStatus.CONFIRMED, "1A", trip, "Asha Rao", "asha@example.com",
                new BigDecimal("850.00"), Instant.parse("2030-01-01T04:30:00Z"), null);
        when(bookingService.history(cleaned, firstPage))
                .thenReturn(new PageResponse<>(List.of(booking), 0, 10, 1, 1));

        mockMvc.perform(post("/api/bookings/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reference":" k7mpx2rd ","email":" Asha@Example.com "}"""))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"content":[
                            {"reference":"K7MPX2RD","status":"CONFIRMED","seatNumber":"1A",
                             "trip":{"id":1,
                                     "bus":{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                                            "seatRows":10,"totalSeats":40},
                                     "route":{"id":1,"origin":"Mangalore","destination":"Bengaluru"},
                                     "departureTime":"2030-01-15T21:00:00","arrivalTime":"2030-01-16T05:30:00",
                                     "fare":850.00},
                             "passengerName":"Asha Rao","email":"asha@example.com","fare":850.00,
                             "createdAt":"2030-01-01T04:30:00Z","cancelledAt":null}],
                         "page":0,"size":10,"totalElements":1,"totalPages":1}""", JsonCompareMode.STRICT));

        verify(bookingService).history(cleaned, firstPage);
    }

    @Test
    void historyWithAPageOutsideTheLimitsReturns400() throws Exception {
        mockMvc.perform(post("/api/bookings/search?page=-1&size=51")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reference":"K7MPX2RD","email":"asha@example.com"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(contains("page", "size")));
    }

    @Test
    void historyWithAPageThatIsNotANumberReturns400() throws Exception {
        mockMvc.perform(post("/api/bookings/search?page=abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reference":"K7MPX2RD","email":"asha@example.com"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(contains("page")))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("has the wrong format"));
    }

    @Test
    void historyWithoutReferenceAndEmailReturns400() throws Exception {
        mockMvc.perform(post("/api/bookings/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field").value(contains("email", "reference")));
    }
}
