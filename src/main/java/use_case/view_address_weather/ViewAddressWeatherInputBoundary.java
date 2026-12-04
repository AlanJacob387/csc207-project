package use_case.view_address_weather;

/** Looks up the daily forecast for an address and date. */
public interface ViewAddressWeatherInputBoundary {
    void execute(ViewAddressWeatherInputData input);
}
