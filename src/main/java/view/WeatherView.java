package view;

import java.awt.BorderLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import entity.Role;
import interface_adapter.Session;
import interface_adapter.view_address_weather.ViewAddressWeatherController;
import interface_adapter.view_address_weather.ViewAddressWeatherViewModel;
import use_case.view_event_weather.WeatherForecast;

/** Forecasts for a coach's chosen address and rain risk for scheduled events. */
public final class WeatherView extends JPanel {
    private static final long serialVersionUID = 1L;

    private final ViewAddressWeatherController controller;
    private final ViewAddressWeatherViewModel model;
    private final Session session;
    private final JTextField address = UiStyle.field(new JTextField());
    private final JTextField date = UiStyle.field(new JTextField());
    private final JButton check = UiStyle.primaryButton("Check forecast");
    private final JTextArea result = WeatherDisplay.result(4, "addressForecastResult", "Address forecast and status");
    private final JPanel lookup;

    /** Builds the Weather page with separate controls for one address and upcoming events. */
    public WeatherView(ViewAddressWeatherController controller, ViewAddressWeatherViewModel model,
                       RainRiskPanel risks, Session session) {
        this.controller = controller;
        this.model = model;
        this.session = session;
        final JPanel content = ScrollablePage.addTo(this, 12);

        final JPanel heading = UiStyle.stack();
        heading.add(UiStyle.label("Weather", Font.BOLD, 24, UiStyle.INK));
        heading.add(UiStyle.gap(4));
        heading.add(UiStyle.label("Daily forecasts are available up to 15 days ahead.",
                Font.PLAIN, 14, UiStyle.MUTED));
        lookup = buildLookup();

        final JPanel body = UiStyle.clear(new BorderLayout(0, UiStyle.px(12)));
        body.add(lookup, BorderLayout.NORTH);
        body.add(risks, BorderLayout.CENTER);
        content.add(heading, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);
        content.add(WeatherDisplay.attribution(), BorderLayout.SOUTH);

        model.addPropertyChangeListener(event -> render());
        session.addPropertyChangeListener(event -> resetForm());
        resetForm();
    }

    private JPanel buildLookup() {
        address.setName("forecastAddress");
        address.setToolTipText("Include the street number, street name and city.");
        date.setName("forecastDate");
        check.addActionListener(event -> submit());
        address.addActionListener(event -> submit());
        date.addActionListener(event -> submit());

        final JPanel dateRow = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        dateRow.add(UiStyle.fieldBlock("Date (YYYY-MM-DD)", date), BorderLayout.CENTER);
        final JPanel actions = UiStyle.clear(new BorderLayout());
        actions.add(check, BorderLayout.SOUTH);
        dateRow.add(actions, BorderLayout.EAST);

        final JPanel fields = UiStyle.stack();
        fields.add(UiStyle.label("Forecast by address", Font.BOLD, 18, UiStyle.INK));
        fields.add(UiStyle.gap(10));
        fields.add(UiStyle.fieldBlock("Street address", address));
        fields.add(UiStyle.gap(5));
        fields.add(UiStyle.label("For example, 55 Harbord Street, Toronto, ON", Font.PLAIN, 12, UiStyle.MUTED));
        fields.add(UiStyle.gap(8));
        fields.add(dateRow);
        fields.add(UiStyle.gap(10));
        fields.add(WeatherDisplay.scroll(result));

        final JPanel card = new UiStyle.Card(new BorderLayout(), 14);
        card.setBorder(UiStyle.pad(16, 20, 16, 20));
        card.add(fields);
        return card;
    }

    private void submit() {
        if (!check.isEnabled()) {
            return;
        }
        LocalDate day;
        try {
            day = LocalDate.parse(date.getText().strip());
        }
        catch (DateTimeParseException ex) {
            day = null;
        }
        controller.execute(address.getText(), day);
    }

    private void resetForm() {
        address.setText("");
        date.setText(LocalDate.now().plusDays(1).toString());
        lookup.setVisible(session.getCurrentRole() == Role.COACH);
        render();
    }

    private void render() {
        final boolean ready = session.getCurrentRole() == Role.COACH && !model.isLoading();
        address.setEnabled(ready);
        date.setEnabled(ready);
        check.setEnabled(ready);
        final WeatherForecast forecast = model.getForecast();
        result.setText(forecast == null ? model.getMessage() : WeatherDisplay.forecastText(forecast));
        result.setCaretPosition(0);
    }
}
