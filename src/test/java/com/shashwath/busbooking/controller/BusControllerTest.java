package com.shashwath.busbooking.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shashwath.busbooking.dto.BusResponse;
import com.shashwath.busbooking.dto.CreateBusRequest;
import com.shashwath.busbooking.service.BusService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BusController.class)
class BusControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BusService busService;

    @Test
    void createCleansTheInputAndReturns201() throws Exception {
        CreateBusRequest cleaned = new CreateBusRequest("KA19AB1234", "Coastal Express", 10);
        when(busService.create(cleaned)).thenReturn(new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40));

        mockMvc.perform(post("/api/buses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"registrationNumber":"ka-19 ab 1234","name":" Coastal Express ","seatRows":10}"""))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                         "seatRows":10,"totalSeats":40}""", JsonCompareMode.STRICT));

        verify(busService).create(cleaned);
    }

    @Test
    void listReturnsBusesWithTotalSeats() throws Exception {
        when(busService.list()).thenReturn(List.of(
                new BusResponse(1L, "KA19AB1234", "Coastal Express", 10, 40),
                new BusResponse(2L, "KA19CD5678", "Night Rider", 8, 32)));

        mockMvc.perform(get("/api/buses"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":1,"registrationNumber":"KA19AB1234","name":"Coastal Express",
                          "seatRows":10,"totalSeats":40},
                         {"id":2,"registrationNumber":"KA19CD5678","name":"Night Rider",
                          "seatRows":8,"totalSeats":32}]""", JsonCompareMode.STRICT));
    }
}
