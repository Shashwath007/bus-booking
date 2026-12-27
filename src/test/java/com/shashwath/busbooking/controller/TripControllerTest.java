package com.shashwath.busbooking.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shashwath.busbooking.dto.BusResponse;
import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.RouteResponse;
import com.shashwath.busbooking.dto.SeatMapResponse;
import com.shashwath.busbooking.dto.SeatResponse;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.dto.TripSearchRequest;
import com.shashwath.busbooking.dto.TripSearchResponse;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.service.TripService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TripController.class)
class TripControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TripService tripService;

    @Test
    void createReturns201WithBusAndRoute() throws Exception {
        LocalDateTime departure = LocalDateTime.of(2030, 1, 15, 21, 0);
        LocalDateTime arrival = LocalDateTime.of(2030, 1, 16, 5, 30);
        when(tripService.create(new CreateTripRequest(1L, 1L, departure, arrival, new BigDecimal("850"))))
                .thenReturn(new TripResponse(
                        1L,
                        new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                        new RouteResponse(1L, "Mangalore", "Bengaluru"),
                        departure,
                        arrival,
                        new BigDecimal("850.00")));

        mockMvc.perform(post("/api/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"busId":1,"routeId":1,"departureTime":"2030-01-15T21:00",
                                 "arrivalTime":"2030-01-16T05:30","fare":850}"""))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"id":1,
                         "bus":{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                                "seatRows":10,"totalSeats":40},
                         "route":{"id":1,"origin":"Mangalore","destination":"Bengaluru"},
                         "departureTime":"2030-01-15T21:00:00",
                         "arrivalTime":"2030-01-16T05:30:00",
                         "fare":850.00}""", JsonCompareMode.STRICT));
    }

    @Test
    void missingFieldsReturn400() throws Exception {
        mockMvc.perform(post("/api/trips").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        contains("arrivalTime", "busId", "departureTime", "fare", "routeId")))
                .andExpect(jsonPath("$.fieldErrors[*].message", everyItem(is("must not be null"))));
    }

    @Test
    void wrongDateFormatReturns400() throws Exception {
        mockMvc.perform(post("/api/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"busId":1,"routeId":1,"departureTime":"15-01-2030 21:00",
                                 "arrivalTime":"2030-01-16T05:30","fare":850}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "The request body is missing, is not valid JSON, or has a value of the wrong type"));
    }

    @Test
    void searchCleansTheCitiesAndReturnsTrips() throws Exception {
        TripSearchRequest cleaned = new TripSearchRequest("Mangalore", "Bengaluru", LocalDate.of(2030, 1, 15));
        when(tripService.search(cleaned)).thenReturn(List.of(new TripSearchResponse(
                1L,
                new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                new RouteResponse(1L, "Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"),
                38)));

        mockMvc.perform(get("/api/trips")
                        .param("from", " Mangalore ")
                        .param("to", "Bengaluru")
                        .param("date", "2030-01-15"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":1,
                          "bus":{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                                 "seatRows":10,"totalSeats":40},
                          "route":{"id":1,"origin":"Mangalore","destination":"Bengaluru"},
                          "departureTime":"2030-01-15T21:00:00",
                          "arrivalTime":"2030-01-16T05:30:00",
                          "fare":850.00,
                          "availableSeats":38}]""", JsonCompareMode.STRICT));

        verify(tripService).search(cleaned);
    }

    @Test
    void searchWithoutParametersReturns400() throws Exception {
        mockMvc.perform(get("/api/trips"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", contains("date", "from", "to")))
                .andExpect(jsonPath("$.fieldErrors[*].message",
                        contains("must not be null", "must not be blank", "must not be blank")));
    }

    @Test
    void searchWithAWrongDateReturns400WithoutRepeatingIt() throws Exception {
        MockHttpServletResponse response = mockMvc.perform(get("/api/trips")
                        .param("from", "Mangalore")
                        .param("to", "Bengaluru")
                        .param("date", "tomorrow"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("date"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("has the wrong format"))
                .andReturn().getResponse();

        assertThat(response.getContentAsString()).doesNotContain("tomorrow");
        assertThat(response.getHeaderNames())
                .flatExtracting(response::getHeaders)
                .noneMatch(value -> value.contains("tomorrow"));
    }

    @Test
    void timeWithATimeZoneReturns400() throws Exception {
        mockMvc.perform(post("/api/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"busId":1,"routeId":1,"departureTime":"2030-01-15T21:00:00Z",
                                 "arrivalTime":"2030-01-16T05:30","fare":850}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "The request body is missing, is not valid JSON, or has a value of the wrong type"));
    }

    @Test
    void seatMapReturnsTripAndSeats() throws Exception {
        TripResponse trip = new TripResponse(
                1L,
                new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                new RouteResponse(1L, "Mangalore", "Bengaluru"),
                LocalDateTime.of(2030, 1, 15, 21, 0),
                LocalDateTime.of(2030, 1, 16, 5, 30),
                new BigDecimal("850.00"));
        when(tripService.seatMap(1L)).thenReturn(new SeatMapResponse(trip, List.of(
                new SeatResponse("1A", 1, SeatStatus.FREE),
                new SeatResponse("1B", 1, SeatStatus.BOOKED))));

        mockMvc.perform(get("/api/trips/1/seats"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"trip":{"id":1,
                                 "bus":{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                                        "seatRows":10,"totalSeats":40},
                                 "route":{"id":1,"origin":"Mangalore","destination":"Bengaluru"},
                                 "departureTime":"2030-01-15T21:00:00",
                                 "arrivalTime":"2030-01-16T05:30:00",
                                 "fare":850.00},
                         "seats":[{"seatNumber":"1A","row":1,"status":"FREE"},
                                  {"seatNumber":"1B","row":1,"status":"BOOKED"}]}""", JsonCompareMode.STRICT));
    }

    @Test
    void seatMapOfAnUnknownTripReturns404() throws Exception {
        when(tripService.seatMap(999L)).thenThrow(new NotFoundException("There is no trip with this id"));

        mockMvc.perform(get("/api/trips/999/seats"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("There is no trip with this id"));
    }

    @Test
    void seatMapWithATextAsIdReturns400() throws Exception {
        mockMvc.perform(get("/api/trips/abc/seats"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A value in the request has the wrong type"));
    }
}
