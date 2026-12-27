package com.shashwath.busbooking.config;

import com.shashwath.busbooking.dto.CreateBusRequest;
import com.shashwath.busbooking.dto.CreateRouteRequest;
import com.shashwath.busbooking.dto.CreateTripRequest;
import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.service.BusService;
import com.shashwath.busbooking.service.RouteService;
import com.shashwath.busbooking.service.TripService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Uses the services, so that the demo data follows the same rules as real data.
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    private static final int DAYS = 7;

    private final BusRepository busRepository;
    private final RouteRepository routeRepository;
    private final TripRepository tripRepository;
    private final BusService busService;
    private final RouteService routeService;
    private final TripService tripService;
    private final Clock clock;

    public DemoDataLoader(BusRepository busRepository, RouteRepository routeRepository,
            TripRepository tripRepository, BusService busService, RouteService routeService,
            TripService tripService, Clock clock) {
        this.busRepository = busRepository;
        this.routeRepository = routeRepository;
        this.tripRepository = tripRepository;
        this.busService = busService;
        this.routeService = routeService;
        this.tripService = tripService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (busRepository.count() > 0) {
            return;
        }

        Long coastalExpress = createBus("KA19AB1234", "Coastal Express", 10);
        Long nightRider = createBus("KA19CD5678", "Night Rider", 8);
        Long hillLine = createBus("KA09EF9012", "Hill Line", 9);

        Long mangaloreToBengaluru = createRoute("Mangalore", "Bengaluru");
        Long bengaluruToMangalore = createRoute("Bengaluru", "Mangalore");
        Long mangaloreToMysuru = createRoute("Mangalore", "Mysuru");
        Long mysuruToMangalore = createRoute("Mysuru", "Mangalore");

        LocalDate today = LocalDate.now(clock);
        for (int offset = 1; offset <= DAYS; offset++) {
            LocalDate day = today.plusDays(offset);
            LocalDate nextDay = day.plusDays(1);
            createTrip(coastalExpress, bengaluruToMangalore, day.atTime(9, 0), day.atTime(17, 30), 850);
            createTrip(coastalExpress, mangaloreToBengaluru, day.atTime(21, 0), nextDay.atTime(5, 30), 850);
            createTrip(nightRider, mangaloreToBengaluru, day.atTime(8, 0), day.atTime(16, 0), 700);
            createTrip(nightRider, bengaluruToMangalore, day.atTime(22, 0), nextDay.atTime(6, 0), 900);
            createTrip(hillLine, mangaloreToMysuru, day.atTime(7, 0), day.atTime(13, 0), 500);
            createTrip(hillLine, mysuruToMangalore, day.atTime(15, 0), day.atTime(21, 0), 500);
        }
        log.info("Demo data created: {} buses, {} routes, {} trips",
                busRepository.count(), routeRepository.count(), tripRepository.count());
    }

    private Long createBus(String registrationNumber, String name, int seatRows) {
        return busService.create(new CreateBusRequest(registrationNumber, name, seatRows)).id();
    }

    private Long createRoute(String origin, String destination) {
        return routeService.create(new CreateRouteRequest(origin, destination)).id();
    }

    private void createTrip(Long busId, Long routeId, LocalDateTime departure, LocalDateTime arrival, int fare) {
        tripService.create(new CreateTripRequest(busId, routeId, departure, arrival, BigDecimal.valueOf(fare)));
    }
}
