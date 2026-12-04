package interface_adapter.view_address_weather;

import use_case.view_address_weather.ViewAddressWeatherOutputBoundary;
import use_case.view_address_weather.ViewAddressWeatherOutputData;

/** Updates the forecast form with the result of its current request. */
public class ViewAddressWeatherPresenter implements ViewAddressWeatherOutputBoundary {
    private final ViewAddressWeatherViewModel model;

    public ViewAddressWeatherPresenter(ViewAddressWeatherViewModel model) {
        this.model = model;
    }

    @Override
    public void prepareSuccessView(ViewAddressWeatherOutputData data) {
        model.showData(data);
    }

    @Override
    public void prepareFailView(String message) {
        model.showError(message);
    }
}
