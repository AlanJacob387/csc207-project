package use_case.view_address_weather;

/** Presents the forecast or explains why the request could not be completed. */
public interface ViewAddressWeatherOutputBoundary {
    void prepareSuccessView(ViewAddressWeatherOutputData data);
    void prepareFailView(String message);
}
