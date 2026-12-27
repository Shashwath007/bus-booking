package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.entity.Route;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class RouteRepositoryTest {

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savedRouteCanBeReadBack() {
        Long id = routeRepository.save(new Route("Mangalore", "Bengaluru")).getId();
        assertThat(id).isNotNull();

        // Without this, the read would return the cached object instead of the stored row.
        entityManager.flush();
        entityManager.clear();

        Route found = routeRepository.findById(id).orElseThrow();
        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getOrigin()).isEqualTo("Mangalore");
        assertThat(found.getDestination()).isEqualTo("Bengaluru");
    }

    @Test
    void existsIgnoresCaseButNotDirection() {
        routeRepository.save(new Route("Mangalore", "Bengaluru"));

        assertThat(routeRepository.existsByOriginIgnoreCaseAndDestinationIgnoreCase("mangalore", "BENGALURU"))
                .isTrue();
        assertThat(routeRepository.existsByOriginIgnoreCaseAndDestinationIgnoreCase("Bengaluru", "Mangalore"))
                .isFalse();
    }

    @Test
    void duplicateRouteIsRejected() {
        routeRepository.saveAndFlush(new Route("Mangalore", "Bengaluru"));

        assertThatThrownBy(() -> routeRepository.saveAndFlush(new Route("Mangalore", "Bengaluru")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void routeWithinTheSameCityIsRejected() {
        assertThatThrownBy(() -> routeRepository.saveAndFlush(new Route("Mangalore", "Mangalore")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("CK_ROUTES_DIFFERENT_CITIES");
    }
}
