package com.shashwath.busbooking.dto;

final class CityNames {

    private CityNames() {
    }

    static String clean(String city) {
        return city == null ? null : city.strip().replaceAll("\\s+", " ");
    }
}
