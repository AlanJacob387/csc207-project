package view;

import java.awt.BorderLayout;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import interface_adapter.Session;
import interface_adapter.flag_rain_risk.FlagRainRiskController;
import interface_adapter.flag_rain_risk.FlagRainRiskViewModel;
import use_case.flag_rain_risk.FlagRainRiskOutputData;

/** Checks upcoming authorized events on demand and publishes measured flags to schedule views. */
public class RainRiskPanel extends UiStyle.Card {
    private static final DateTimeFormatter EVENT_TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm");
    private final FlagRainRiskController controller;
    private final FlagRainRiskViewModel model;
    private final Session session;
    private final JButton check = UiStyle.secondaryButton("Check rain risk");
    private final JTextArea result = WeatherDisplay.result(3, "rainRiskResult", "Upcoming event rain risk and status");
    private Consumer<Map<String, String>> onFlags = flags -> {
    };
    private String teamId;

    /** Connects an accessible on-demand forecast panel to the shared session. */
    public RainRiskPanel(FlagRainRiskController controller, FlagRainRiskViewModel model, Session session) {
        super(new BorderLayout(0, UiStyle.px(10)), 14);
        this.controller = controller;
        this.model = model;
        this.session = session;
        setBorder(UiStyle.pad(16, 20, 16, 20));

        final JPanel heading = UiStyle.clear(new BorderLayout(UiStyle.px(12), 0));
        heading.add(UiStyle.label("Upcoming rain risk", Font.BOLD, 18, UiStyle.INK), BorderLayout.CENTER);
        heading.add(check, BorderLayout.EAST);
        add(heading, BorderLayout.NORTH);
        add(WeatherDisplay.scroll(result), BorderLayout.CENTER);
        check.addActionListener(event -> refresh());
        model.addPropertyChangeListener(event -> render());
        session.addPropertyChangeListener(event -> {
            teamId = null;
            controller.clear();
        });
        render();
    }

    /** Starts the explicit upcoming-event forecast check. */
    public void refresh() {
        if (session.isLoggedIn()) {
            controller.execute(teamId);
        }
    }

    /** Changes the scope without starting network calls. A null team includes all accessible teams. */
    public void setTeamId(String value) {
        teamId = value;
        controller.clear();
    }

    /** Cancels loading and removes weather belonging to the previous context. */
    public void clear() {
        controller.clear();
    }

    /** Publishes the measured risk labels used by the calendar and event list. */
    public void setOnFlags(Consumer<Map<String, String>> callback) {
        if (callback == null) {
            onFlags = flags -> { };
        }
        else {
            onFlags = callback;
        }
        onFlags.accept(model.getFlags());
    }

    private void render() {
        check.setEnabled(session.isLoggedIn() && !model.isLoading());
        final StringBuilder text = new StringBuilder(model.getMessage());
        final FlagRainRiskOutputData data = model.getData();
        if (data != null) {
            for (FlagRainRiskOutputData.EventRisk event : data.events()) {
                text.append("\n\n").append(EVENT_TIME.format(event.dateTime())).append(" — ").append(event.location())
                        .append("\n").append(event.status());
            }
        }
        result.setText(text.toString());
        result.setCaretPosition(0);
        onFlags.accept(model.getFlags());
    }
}
