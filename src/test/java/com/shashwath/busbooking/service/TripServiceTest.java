package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.dto.SeatMapResponse;
import com.shashwath.busbooking.dto.SeatResponse;
import com.shashwath.busbooking.dto.TripResponse;
import com.shashwath.busbooking.dto.TripSearchRequest;
import com.shashwath.busbooking.dto.TripSearchResponse;
import com.shashwath.busbooking.entity.Bus;
import com.shashwath.busbooking.entity.Route;
import com.shashwath.busbooking.entity.SeatStatus;
import com.shashwath.busbooking.entity.Trip;
import com.shashwath.busbooking.entity.TripSeat;
import com.shashwath.busbooking.exception.ConflictException;
import com.shashwath.busbooking.exception.InvalidFieldException;
import com.shashwath.busbooking.exception.NotFoundException;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import com.shashwath.busbooking.repository.TripWithFreeSeats;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class TripServiceTest {

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final LocalDateTime NOW = LocalDateTime.of(2030, 1, 1, 10, 0);
    private static final LocalDateTime DEPARTURE = LocalDateTime.of(2030, 1, 15, 21, 0);
    private static final LocalDateTime ARRIVAL = LocalDateTime.of(2030, 1, 16, 5, 30);

    @Mock
    private TripRepository tripRepository;

    @Mock
    private TripSeatRepository tripSeatRepository;

    @Mock
    private BusRepository busRepository;

    @Mock
    private RouteRepository routeRepository;

    @Captor
    private ArgumentCaptor<List<TripSeat>> savedSeats;

    private TripService tripService;

    @BeforeEach
    void createServiceWithFixedClock() {
        Clock clock = Clock.fixed(NOW.atZone(INDIA).toInstant(), INDIA);
        tripService = new TripService(tripRepository, tripSeatRepository, busRepository, routeRepository, clock);
    }

    @Test
    void createSavesTheTripWithAllItsSeats() {
        busAndRouteExist();
        when(tripRepository.saveAndFlush(any(Trip.class))).thenAnswer(returnsFirstArg());

        TripResponse response = tripService.create(request(DEPARTURE, ARRIVAL));

        verify(tripRepository).saveAndFlush(any(Trip.class));
        verify(tripSeatRepository).saveAll(savedSeats.capture());
        assertThat(savedSeats.getValue()).hasSize(40);
        assertThat(response.bus().registrationNumber()).isEqualTo("KA19AB1234");
        assertThat(response.route().origin()).isEqualTo("Mangalore");
        assertThat(response.departureTime()).isEqualTo(DEPARTURE);
        assertThat(response.arrivalTime()).isEqualTo(ARRIVAL);
        assertThat(response.fare()).isEqualTo(new BigDecimal("850.00"));
    }

    @Test
    void arrivalAtTheDepartureTimeIsRejectedBeforeAnyQuery() {
        assertInvalidField(() -> tripService.create(request(DEPARTURE, DEPARTURE)),
                "arrivalTime", "must be after the departure time");
        verifyNoInteractions(tripRepository, tripSeatRepository, busRepository, routeRepository);
    }

    @Test
    void departureAtTheCurrentTimeIsRejected() {
        assertInvalidField(() -> tripService.create(request(NOW, ARRIVAL)),
                "departureTime", "must be in the future");
    }

    @Test
    void unknownBusIsRejected() {
        when(busRepository.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        assertInvalidField(() -> tripService.create(request(DEPARTURE, ARRIVAL)),
                "busId", "must be the id of an existing bus");
    }

    @Test
    void unknownRouteIsRejected() {
        when(busRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(new Bus("KA19AB1234", "Coastal Express", 10)));
        when(routeRepository.findById(2L)).thenReturn(Optional.empty());

        assertInvalidField(() -> tripService.create(request(DEPARTURE, ARRIVAL)),
                "routeId", "must be the id of an existing route");
    }

    @Test
    void overlappingTripIsRejectedWithoutSaving() {
        busAndRouteExist();
        when(tripRepository.existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(any(), any(), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> tripService.create(request(DEPARTURE, ARRIVAL)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This bus already has a trip at that time");
        verify(tripRepository).existsByBusIdAndDepartureTimeBeforeAndArrivalTimeAfter(null, ARRIVAL, DEPARTURE);
        verify(tripRepository, never()).saveAndFlush(any());
        verifyNoInteractions(tripSeatRepository);
    }

    @Test
    void conflictIsReportedWhenTheDatabaseRejectsTheTrip() {
        busAndRouteExist();
        when(tripRepository.saveAndFlush(any(Trip.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> tripService.create(request(DEPARTURE, ARRIVAL)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("This bus already has a trip at that time");
        verifyNoInteractions(tripSeatRepository);
    }

    @Test
    void searchPassesTheDayAndTheCurrentTimeToTheRepository() {
        Trip trip = new Trip(new Bus("KA19AB1234", "Coastal Express", 10), new Route("Mangalore", "New Delhi"),
                DEPARTURE, ARRIVAL, new BigDecimal("850.00"));
        TripWithFreeSeats result = mock(TripWithFreeSeats.class);
        when(result.getTrip()).thenReturn(trip);
        when(result.getFreeSeats()).thenReturn(38L);
        when(tripRepository.search("Mangalore", "New Delhi",
                LocalDateTime.of(2030, 1, 15, 0, 0), LocalDateTime.of(2030, 1, 16, 0, 0), NOW,
                NOW.atZone(INDIA).toInstant()))
                .thenReturn(List.of(result));

        List<TripSearchResponse> found = tripService.search(
                new TripSearchRequest(" Mangalore ", "New   Delhi", LocalDate.of(2030, 1, 15)));

        assertThat(found).hasSize(1);
        assertThat(found.get(0).bus().registrationNumber()).isEqualTo("KA19AB1234");
        assertThat(found.get(0).departureTime()).isEqualTo(DEPARTURE);
        assertThat(found.get(0).availableSeats()).isEqualTo(38);
    }

    @Test
    void departureMoreThanOneYearAheadIsRejected() {
        LocalDateTime departure = NOW.plusYears(1).plusMinutes(1);

        assertInvalidField(() -> tripService.create(request(departure, departure.plusHours(8))),
                "departureTime", "must be within the next year");
    }

    @Test
    void arrivalMoreThanThreeDaysAfterDepartureIsRejected() {
        assertInvalidField(() -> tripService.create(request(DEPARTURE, DEPARTURE.plusDays(3).plusMinutes(1))),
                "arrivalTime", "must be at most 3 days after the departure time");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2029-12-31", "2031-01-02", "+999999999-12-31", "-999999999-01-01"})
    void searchOutsideThePlannedRangeReturnsNothingWithoutAQuery(LocalDate date) {
        assertThat(tripService.search(new TripSearchRequest("Mangalore", "Bengaluru", date))).isEmpty();
        verifyNoInteractions(tripRepository, tripSeatRepository, busRepository, routeRepository);
    }

    @Test
    void seatMapReturnsTheTripAndKeepsTheSeatOrder() {
        Trip trip = new Trip(new Bus("KA19AB1234", "Coastal Express", 2), new Route("Mangalore", "Bengaluru"),
                DEPARTURE, ARRIVAL, new BigDecimal("850.00"));
        when(tripRepository.findWithBusAndRouteById(1L)).thenReturn(Optional.of(trip));
        when(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(1L))
                .thenReturn(TripSeat.forTrip(trip).reversed());

        SeatMapResponse seatMap = tripService.seatMap(1L);

        assertThat(seatMap.trip().bus().registrationNumber()).isEqualTo("KA19AB1234");
        assertThat(seatMap.trip().departureTime()).isEqualTo(DEPARTURE);
        assertThat(seatMap.seats()).extracting(SeatResponse::seatNumber)
                .containsExactly("2D", "2C", "2B", "2A", "1D", "1C", "1B", "1A");
    }

    @Test
    void seatMapShowsOnlyRunningHoldsAsHeld() {
        Trip trip = new Trip(new Bus("KA19AB1234", "Coastal Express", 1), new Route("Mangalore", "Bengaluru"),
                DEPARTURE, ARRIVAL, new BigDecimal("850.00"));
        Instant now = NOW.atZone(INDIA).toInstant();
        List<TripSeat> seats = TripSeat.forTrip(trip);
        seats.get(0).hold("running", now.plusSeconds(1));
        seats.get(1).hold("expired", now);
        when(tripRepository.findWithBusAndRouteById(1L)).thenReturn(Optional.of(trip));
        when(tripSeatRepository.findByTripIdOrderBySeatRowAscSeatNumberAsc(1L)).thenReturn(seats);

        assertThat(tripService.seatMap(1L).seats()).extracting(SeatResponse::status)
                .containsExactly(SeatStatus.HELD, SeatStatus.FREE, SeatStatus.FREE, SeatStatus.FREE);
    }

    @Test
    void seatMapOfAnUnknownTripIsNotFound() {
        when(tripRepository.findWithBusAndRouteById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tripService.seatMap(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("There is no trip with this id");
    }

    private void busAndRouteExist() {
        when(busRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(new Bus("KA19AB1234", "Coastal Express", 10)));
        when(routeRepository.findById(2L)).thenReturn(Optional.of(new Route("Mangalore", "Bengaluru")));
    }

    private static CreateTripRequest request(LocalDateTime departure, LocalDateTime arrival) {
        return new CreateTripRequest(1L, 2L, departure, arrival, new BigDecimal("850"));
    }

    private static void assertInvalidField(ThrowingCallable call, String field, String message) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(InvalidFieldException.class,
                        ex -> assertThat(ex.getField()).isEqualTo(field))
                .hasMessage(message);
    }
}
