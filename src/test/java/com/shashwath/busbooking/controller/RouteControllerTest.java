package com.shashwath.busbooking.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shashwath.busbooking.dto.CreateRouteRequest;
import com.shashwath.busbooking.dto.RouteResponse;
import com.shashwath.busbooking.exception.InvalidFieldException;
import com.shashwath.busbooking.service.RouteService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RouteController.class)
class RouteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RouteService routeService;

    @Test
    void createCleansTheInputAndReturns201() throws Exception {
        CreateRouteRequest cleaned = new CreateRouteRequest("Mangalore", "New Delhi");
        when(routeService.create(cleaned)).thenReturn(new RouteResponse(1L, "Mangalore", "New Delhi"));

        mockMvc.perform(post("/api/routes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origin":" Mangalore ","destination":"New   Delhi"}"""))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"id":1,"origin":"Mangalore","destination":"New Delhi"}""", JsonCompareMode.STRICT));

        verify(routeService).create(cleaned);
    }

    @Test
    void listReturnsRoutes() throws Exception {
        when(routeService.list()).thenReturn(List.of(
                new RouteResponse(2L, "Bengaluru", "Mangalore"),
                new RouteResponse(1L, "Mangalore", "Bengaluru")));

        mockMvc.perform(get("/api/routes"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id":2,"origin":"Bengaluru","destination":"Mangalore"},
                         {"id":1,"origin":"Mangalore","destination":"Bengaluru"}]""", JsonCompareMode.STRICT));
    }

    @Test
    void invalidFieldFromTheServiceReturns400() throws Exception {
        when(routeService.create(any()))
                .thenThrow(new InvalidFieldException("destination", "must be different from the origin"));

        mockMvc.perform(post("/api/routes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"origin":"Mangalore","destination":"mangalore"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Some fields are not valid"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("destination"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be different from the origin"));
    }
}
