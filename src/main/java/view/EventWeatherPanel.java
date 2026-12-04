package view;

import java.awt.BorderLayout;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import interface_adapter.Session;
import interface_adapter.view_event_weather.ViewEventWeatherController;
import interface_adapter.view_event_weather.ViewEventWeatherViewModel;
import use_case.view_event_weather.ViewEventWeatherOutputData;

/** Checks the saved venue address or a street address supplied for this forecast. */
public class EventWeatherPanel extends UiStyle.Card {
    private final ViewEventWeatherController controller;
    private final ViewEventWeatherViewModel model;
    private final Session session;
    private final JTextField address = UiStyle.field(new JTextField());
    private final JButton check = UiStyle.primaryButton("Check weather");
    private final JTextArea result = WeatherDisplay.result(4, "eventWeatherResult", "Event forecast and status");
    private String eventId;
    private boolean canCheckEvent;

    /** Connects an accessible on-demand forecast panel to the shared session. */
    public EventWeatherPanel(ViewEventWeatherController controller, ViewEventWeatherViewModel model, Session session) {
        super(new BorderLayout(0, UiStyle.px(10)), 14);
        this.controller = controller;
        this.model = model;
        this.session = session;
        setBorder(UiStyle.pad(14, 16, 14, 16));

        address.setName("weatherLocation");
        final JPanel controls = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        controls.add(UiStyle.fieldBlock("Venue street address", address), BorderLayout.CENTER);
        final JPanel actions = UiStyle.clear(new BorderLayout());
        actions.add(check, BorderLayout.SOUTH);
        controls.add(actions, BorderLayout.EAST);
        final JPanel heading = UiStyle.stack();
        heading.add(UiStyle.label("Event weather", Font.BOLD, 18, UiStyle.INK));
        heading.add(UiStyle.gap(8));
        heading.add(controls);
        heading.add(UiStyle.gap(6));
        heading.add(UiStyle.label("Include the street number, street name and city.",
                Font.PLAIN, 12, UiStyle.MUTED));
        add(heading, BorderLayout.NORTH);
        add(WeatherDisplay.scroll(result), BorderLayout.CENTER);
        add(WeatherDisplay.attribution(), BorderLayout.SOUTH);

        check.addActionListener(event -> controller.execute(eventId, address.getText()));
        address.addActionListener(event -> check.doClick(0));
        model.addPropertyChangeListener(event -> render());
        session.addPropertyChangeListener(event -> clear());
        render();
    }

    /** Loads only authorization and event metadata. Network access waits for Check weather. */
    public void showEvent(String value) {
        clear();
        eventId = value;
        if (value != null && !value.isBlank() && session.isLoggedIn()) {
            controller.describe(value);
        }
    }

    /** Cancels loading and removes weather belonging to the previous context. */
    public void clear() {
        eventId = null;
        canCheckEvent = false;
        address.setText("");
        controller.clear();
    }

    private void render() {
        final ViewEventWeatherOutputData data = model.getData();
        if (data != null) {
            canCheckEvent = data.canCheck();
            if (address.getText().isBlank()) {
                address.setText(data.location());
            }
        }
        final boolean canCheck = session.isLoggedIn() && canCheckEvent && !model.isLoading();
        check.setEnabled(canCheck);
        address.setEnabled(canCheck);
        result.setText(data == null || data.forecast() == null ? model.getMessage()
                : WeatherDisplay.forecastText(data.forecast()));
        result.setCaretPosition(0);
    }
}
