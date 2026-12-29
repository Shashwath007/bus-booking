package com.shashwath.busbooking.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class BookingReferenceGeneratorTest {

    @Test
    void referencesAreReadableAndDifferent() {
        BookingReferenceGenerator generator = new BookingReferenceGenerator();

        List<String> references = Stream.generate(generator::next).limit(1000).toList();

        assertThat(references)
                .allMatch(reference -> reference.matches("[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{8}"))
                .doesNotHaveDuplicates();
    }
}
