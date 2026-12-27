package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shashwath.busbooking.dto.BusResponse;
import com.shashwath.busbooking.dto.CreateBusRequest;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.repository.BusRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class BusServiceTest {

    private static final CreateBusRequest REQUEST = new CreateBusRequest("KA19AB1234", "Coastal Express", 10);

    @Mock
    private BusRepository busRepository;

    @InjectMocks
    private BusService busService;

    @Test
    void createSavesTheBusAndReturnsItsValues() {
        when(busRepository.saveAndFlush(any(Bus.class))).thenAnswer(returnsFirstArg());

        BusResponse response = busService.create(REQUEST);

        verify(busRepository).saveAndFlush(any(Bus.class));
        assertThat(response.registrationNumber()).isEqualTo("KA19AB1234");
        assertThat(response.name()).isEqualTo("Coastal Express");
        assertThat(response.seatRows()).isEqualTo(10);
        assertThat(response.totalSeats()).isEqualTo(40);
    }

    @Test
    void createRejectsAnExistingRegistrationNumberWithoutSaving() {
        when(busRepository.existsByRegistrationNumber("KA19AB1234")).thenReturn(true);

        assertThatThrownBy(() -> busService.create(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("A bus with this registration number already exists");
        verify(busRepository, never()).save(any());
        verify(busRepository, never()).saveAndFlush(any());
    }

    @Test
    void createReportsAConflictWhenTheDatabaseRejectsTheBus() {
        when(busRepository.existsByRegistrationNumber("KA19AB1234")).thenReturn(false);
        when(busRepository.saveAndFlush(any(Bus.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> busService.create(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("A bus with this registration number already exists");
    }

    @Test
    void listAsksForSortingByIdAndKeepsTheOrder() {
        when(busRepository.findAll(Sort.by("id"))).thenReturn(List.of(
                new Bus("KA19ZZ9999", "Coastal Express", 10),
                new Bus("KA01AA1111", "Night Rider", 8)));

        assertThat(busService.list())
                .extracting(BusResponse::registrationNumber)
                .containsExactly("KA19ZZ9999", "KA01AA1111");
    }
}
