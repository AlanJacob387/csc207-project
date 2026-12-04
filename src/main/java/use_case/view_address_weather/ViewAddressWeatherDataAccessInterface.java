package use_case.view_address_weather;

import entity.User;

/** Reads the current stored account for a forecast request. */
@FunctionalInterface
public interface ViewAddressWeatherDataAccessInterface {
    User get(String username);
}
