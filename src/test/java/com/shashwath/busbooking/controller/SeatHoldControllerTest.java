package com.shashwath.busbooking.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.shashwath.busbooking.dto.SeatHoldResponse;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.service.SeatHoldService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SeatHoldController.class)
class SeatHoldControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SeatHoldService seatHoldService;

    @Test
    void holdReturns201WithTheToken() throws Exception {
        when(seatHoldService.hold(1L, "1A")).thenReturn(new SeatHoldResponse(
                1L, "1A", "3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35", Instant.parse("2030-01-01T04:35:00Z")));

        mockMvc.perform(post("/api/trips/1/seats/1A/hold"))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"tripId":1,"seatNumber":"1A","holdToken":"3f2b8c1e-5d47-4a9b-8e60-1c7d9f2a4b35",
                         "expiresAt":"2030-01-01T04:35:00Z"}""", JsonCompareMode.STRICT));
    }

    @Test
    void conflictReturns409() throws Exception {
        when(seatHoldService.hold(1L, "1A"))
                .thenThrow(new ConflictException("Someone else is holding this seat right now"));

        mockMvc.perform(post("/api/trips/1/seats/1A/hold"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Someone else is holding this seat right now"));
    }

    @Test
    void lockTimeoutReturns409WithoutTheSql() throws Exception {
        String sql = "select s.id from trip_seats s for update";
        when(seatHoldService.hold(1L, "1A"))
                .thenThrow(new CannotAcquireLockException("could not execute [" + sql + "]"));

        mockMvc.perform(post("/api/trips/1/seats/1A/hold"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Another request is changing this right now. Please try again."))
                .andExpect(content().string(not(containsString(sql))));
    }

    @Test
    void releaseReturns204WithoutABody() throws Exception {
        mockMvc.perform(delete("/api/trips/1/seats/1A/hold").header("Hold-Token", "token"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(seatHoldService).release(1L, "1A", "token");
    }

    @Test
    void releaseWithoutTheHeaderReturns400() throws Exception {
        mockMvc.perform(delete("/api/trips/1/seats/1A/hold"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Required header 'Hold-Token' is not present."));
    }
}
