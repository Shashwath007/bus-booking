package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shashwath.busbooking.dto.CreateRouteRequest;
import com.shashwath.busbooking.dto.RouteResponse;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.InvalidFieldException;
import com.shashwath.busbooking.repository.RouteRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class RouteServiceTest {

    private static final CreateRouteRequest REQUEST = new CreateRouteRequest("Mangalore", "Bengaluru");

    @Mock
    private RouteRepository routeRepository;

    @InjectMocks
    private RouteService routeService;

    @Test
    void createSavesTheRouteAndReturnsItsValues() {
        when(routeRepository.saveAndFlush(any(Route.class))).thenAnswer(returnsFirstArg());

        RouteResponse response = routeService.create(REQUEST);

        verify(routeRepository).saveAndFlush(any(Route.class));
        assertThat(response.origin()).isEqualTo("Mangalore");
        assertThat(response.destination()).isEqualTo("Bengaluru");
    }

    @Test
    void createRejectsTheSameCityInDifferentCase() {
        assertThatThrownBy(() -> routeService.create(new CreateRouteRequest("Mangalore", "MANGALORE")))
                .isInstanceOfSatisfying(InvalidFieldException.class,
                        ex -> assertThat(ex.getField()).isEqualTo("destination"))
                .hasMessage("must be different from the origin");
        verifyNoInteractions(routeRepository);
    }

    @Test
    void createRejectsAnExistingRouteWithoutSaving() {
        when(routeRepository.existsByOriginIgnoreCaseAndDestinationIgnoreCase("Mangalore", "Bengaluru"))
                .thenReturn(true);

        assertThatThrownBy(() -> routeService.create(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This route already exists");
        verify(routeRepository, never()).save(any());
        verify(routeRepository, never()).saveAndFlush(any());
    }

    @Test
    void createReportsAConflictWhenTheDatabaseRejectsTheRoute() {
        when(routeRepository.existsByOriginIgnoreCaseAndDestinationIgnoreCase("Mangalore", "Bengaluru"))
                .thenReturn(false);
        when(routeRepository.saveAndFlush(any(Route.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> routeService.create(REQUEST))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This route already exists");
    }

    @Test
    void listAsksForSortingByBothCitiesAndKeepsTheOrder() {
        when(routeRepository.findAll(Sort.by("origin", "destination"))).thenReturn(List.of(
                new Route("Udupi", "Mysuru"),
                new Route("Bengaluru", "Mangalore")));

        assertThat(routeService.list())
                .extracting(RouteResponse::origin)
                .containsExactly("Udupi", "Bengaluru");
    }
}
