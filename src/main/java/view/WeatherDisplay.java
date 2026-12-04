package view;

import java.awt.Font;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import use_case.view_event_weather.WeatherForecast;

/** Shared formatting for the weather tab and the event forecast. */
final class WeatherDisplay {
    private WeatherDisplay() { }

    static JLabel attribution() {
        return UiStyle.label("Address data © OpenStreetMap contributors · Forecasts by Open-Meteo (CC BY 4.0)",
                Font.PLAIN, 11, UiStyle.MUTED);
    }

    static JTextArea result(int rows, String name, String accessibleName) {
        final JTextArea area = new JTextArea(rows, 28);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(UiStyle.font(Font.PLAIN, 14));
        area.setForeground(UiStyle.INK);
        area.setBackground(UiStyle.HEADER_BAND);
        area.setBorder(UiStyle.pad(10, 12, 10, 12));
        area.setName(name);
        area.getAccessibleContext().setAccessibleName(accessibleName);
        return area;
    }

    static JScrollPane scroll(JTextArea area) {
        final JScrollPane scroll = new JScrollPane(area, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(UiStyle.BORDER));
        scroll.setAlignmentX(JScrollPane.LEFT_ALIGNMENT);
        return scroll;
    }

    static String forecastText(WeatherForecast forecast) {
        return String.format(Locale.ROOT, "%s — %s%nHigh %.1f °C   ·   Precipitation chance %d%%%n%s%n%s%s",
                forecast.date(), forecast.location(), forecast.maxTemperatureCelsius(),
                forecast.precipitationProbabilityPercent(), forecast.isRainRisk()
                        ? "Rain risk (60% or higher)." : "Below the 60% rain-risk threshold.",
                forecast.stale() ? "Offline forecast saved at " : "Fetched at ", forecast.fetchedAt());
    }
}
