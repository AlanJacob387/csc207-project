package interface_adapter.view_address_weather;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

import use_case.view_address_weather.ViewAddressWeatherOutputData;
import use_case.view_event_weather.WeatherForecast;

/** Observable status and result for the coach's address forecast form. */
public class ViewAddressWeatherViewModel {
    private final PropertyChangeSupport support = new PropertyChangeSupport(this);
    private WeatherForecast forecast;
    private String message = "";
    private boolean loading;

    public WeatherForecast getForecast() {
        return forecast;
    }

    public String getMessage() {
        return message;
    }

    public boolean isLoading() {
        return loading;
    }

    void showLoading() {
        update(null, "Loading forecast…", true);
    }

    void showData(ViewAddressWeatherOutputData data) {
        update(data.forecast(), data.message(), false);
    }

    void showError(String error) {
        update(null, error, false);
    }

    void clear() {
        update(null, "", false);
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        support.addPropertyChangeListener(listener);
    }

    private void update(WeatherForecast nextForecast, String nextMessage, boolean nextLoading) {
        forecast = nextForecast;
        message = nextMessage;
        loading = nextLoading;
        support.firePropertyChange("state", null, this);
    }
}
