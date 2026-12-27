package com.shashwath.busbooking.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shashwath.busbooking.controller.BusController;
import com.shashwath.busbooking.service.BusService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BusController.class)
class GlobalExceptionHandlerTest {

    private static final String VALID_BUS = """
            {"registrationNumber":"KA19AB1234","name":"Coastal Express","seatRows":10}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BusService busService;

    @Test
    void invalidFieldsReturn400WithOneSortedEntryPerProblem() throws Exception {
        mockMvc.perform(post("/api/buses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"registrationNumber":"","name":"","seatRows":0}"""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Some fields are not valid"))
                .andExpect(jsonPath("$.path").value("/api/buses"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[*].field", contains("name", "registrationNumber", "seatRows")))
                .andExpect(jsonPath("$.fieldErrors[*].message", contains(
                        "must not be blank", "must not be blank", "must be greater than or equal to 1")));
    }

    @Test
    void brokenJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/buses").contentType(MediaType.APPLICATION_JSON).content("{\"name\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "The request body is missing, is not valid JSON, or has a value of the wrong type"));
    }

    @Test
    void conflictReturns409WithoutFieldErrors() throws Exception {
        when(busService.create(any())).thenThrow(new ConflictException("Already taken"));

        mockMvc.perform(post("/api/buses").contentType(MediaType.APPLICATION_JSON).content(VALID_BUS))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Already taken"))
                .andExpect(jsonPath("$.fieldErrors", empty()));
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        mockMvc.perform(delete("/api/buses"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.message").value("Method 'DELETE' is not supported."));
    }

    @Test
    void unknownAddressReturns404() throws Exception {
        mockMvc.perform(get("/api/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("There is no endpoint at this address"));
    }

    @Test
    void unexpectedErrorReturns500WithoutDetails() throws Exception {
        String privateMessage = "secret detail about table buses";
        when(busService.list()).thenThrow(new IllegalStateException(privateMessage));

        MockHttpServletResponse response = mockMvc.perform(get("/api/buses"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Something went wrong on our side"))
                .andReturn().getResponse();

        assertThat(response.getContentAsString()).doesNotContain(privateMessage);
        assertThat(response.getHeaderNames())
                .flatExtracting(response::getHeaders)
                .noneMatch(value -> value.contains(privateMessage));
    }
}
