package com.shashwath.busbooking.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.shashwath.busbooking.repository.BusRepository;
import com.shashwath.busbooking.repository.RouteRepository;
import com.shashwath.busbooking.repository.TripRepository;
import com.shashwath.busbooking.repository.TripSeatRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// Its own database keeps the demo data away from the other tests.
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:demo")
@ActiveProfiles("demo")
class DemoDataLoaderTest {

    @Autowired
    private DemoDataLoader demoDataLoader;

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private TripSeatRepository tripSeatRepository;

    @Test
    void demoDataIsCreatedOnlyOnce() {
        assertDemoData();

        demoDataLoader.run(new DefaultApplicationArguments());

        assertDemoData();
    }

    private void assertDemoData() {
        assertThat(busRepository.count()).isEqualTo(3);
        assertThat(routeRepository.count()).isEqualTo(4);
        assertThat(tripRepository.count()).isEqualTo(42);
        assertThat(tripSeatRepository.count()).isEqualTo(1512);
    }
}
