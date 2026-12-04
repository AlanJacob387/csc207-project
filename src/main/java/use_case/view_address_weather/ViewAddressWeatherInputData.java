package use_case.view_address_weather;

import java.time.LocalDate;

/** The signed-in coach's address and requested forecast date. */
public record ViewAddressWeatherInputData(String username, String address, LocalDate date) { }
