package use_case.view_address_weather;

import use_case.view_event_weather.WeatherForecast;

/** The usable forecast and any context about its freshness. */
public record ViewAddressWeatherOutputData(WeatherForecast forecast, String message) { }
