package com.shashwath.busbooking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shashwath.busbooking.entity.Bus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class BusRepositoryTest {

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savedBusCanBeReadBack() {
        Long id = busRepository.save(new Bus("KA19AB1234", "Coastal Express", 10)).getId();
        assertThat(id).isNotNull();

        // Without this, the read would return the cached object instead of the stored row.
        entityManager.flush();
        entityManager.clear();

        Bus found = busRepository.findById(id).orElseThrow();
        assertThat(found.getId()).isEqualTo(id);
        assertThat(found.getRegistrationNumber()).isEqualTo("KA19AB1234");
        assertThat(found.getName()).isEqualTo("Coastal Express");
        assertThat(found.getSeatRows()).isEqualTo(10);
        assertThat(found.getTotalSeats()).isEqualTo(40);
    }

    @Test
    void existsByRegistrationNumberFindsOnlySavedNumbers() {
        busRepository.save(new Bus("KA19AB1234", "Coastal Express", 10));

        assertThat(busRepository.existsByRegistrationNumber("KA19AB1234")).isTrue();
        assertThat(busRepository.existsByRegistrationNumber("KA01ZZ9999")).isFalse();
    }

    @Test
    void duplicateRegistrationNumberIsRejected() {
        busRepository.saveAndFlush(new Bus("KA19AB1234", "Coastal Express", 10));

        assertThatThrownBy(() -> busRepository.saveAndFlush(new Bus("KA19AB1234", "Night Rider", 8)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 16})
    void seatRowsOutsideTheAllowedRangeAreRejected(int seatRows) {
        assertThatThrownBy(() -> busRepository.saveAndFlush(new Bus("KA19AB1234", "Coastal Express", seatRows)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("CK_BUSES_SEAT_ROWS");
    }
}
