package use_case.rsvp;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import entity.Event;
import entity.Role;
import entity.RsvpRecord;
import entity.Team;
import entity.User;

import use_case.current_user.CurrentUserInterface;

/** Enforces event timing, team membership and signed-in identity. */
public final class RsvpInteractor implements RsvpInputBoundary {

    private final RsvpDataAccessInterface dao;
    private final RsvpOutputBoundary presenter;
    private final CurrentUserInterface currentUser;
    private final Clock clock;

    public RsvpInteractor(RsvpDataAccessInterface dao,
            RsvpOutputBoundary presenter,
            CurrentUserInterface currentUser) {
        this(dao, presenter, currentUser, Clock.systemDefaultZone());
    }

    public RsvpInteractor(RsvpDataAccessInterface dao,
            RsvpOutputBoundary presenter,
            CurrentUserInterface currentUser,
            Clock clock) {
        this.dao = dao;
        this.presenter = presenter;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Override
    public void execute(RsvpInputData input) {
        if (input == null || input.getEventId() == null
                || input.getEventId().isBlank()) {
            presenter.prepareFailView("Select an event.");
            return;
        }

        try {
            final User user = dao.get(
                    currentUser.getCurrentUsername());

            final Event event = dao.getEvent(input.getEventId());

            final Team team = event == null
                    ? null : dao.getTeam(event.getTeamId());

            if (user == null || team == null || event.isCancelled()) {
                presenter.prepareFailView(
                        "Sign in and select an active event.");
                return;
            }

            final boolean coach = user.getRole() == Role.COACH
                    && user.getUsername().equals(
                            team.getCoachUsername());

            final boolean player = user.getRole() == Role.PLAYER
                    && team.getPlayerUsernames().contains(
                            user.getUsername());

            if (input.getResponse() == null) {
                if (coach) {
                    loadTeamResponses(event, team);
                }
                else if (player) {
                    loadPlayerResponse(event, user);
                }
                else {
                    presenter.prepareFailView(
                            "You cannot view responses for this event.");
                }

                return;
            }

            if (!player) {
                presenter.prepareFailView(
                        "Only players on this team can RSVP.");
                return;
            }

            if (event.getDateTime() == null
                    || !event.getDateTime().isAfter(
                            LocalDateTime.now(clock))) {
                presenter.prepareFailView(
                        "RSVPs are only allowed for future events.");
                return;
            }

            if (input.getResponse() != RsvpRecord.Response.YES
                    && input.getResponse() != RsvpRecord.Response.NO) {
                presenter.prepareFailView(
                        "Choose YES or NO for your RSVP.");
                return;
            }

            dao.saveRsvp(new RsvpRecord(
                    event.getEventId(),
                    user.getUsername(),
                    input.getResponse()));

            presenter.prepareSuccessView(new RsvpOutputData(
                    "RSVP saved.",
                    List.of(new RsvpOutputData.ResponseRow(
                            user.getUsername(), input.getResponse()))));
        }
        catch (IllegalStateException | UncheckedIOException ex) {
            presenter.prepareFailView(
                    "Could not save or load RSVP: " + ex.getMessage());
        }
    }

    private void loadTeamResponses(Event event, Team team) {
        final Map<String, RsvpRecord.Response> saved =
                new HashMap<>();

        for (RsvpRecord record
                : dao.getRsvpsForEvent(event.getEventId())) {
            saved.put(record.getPlayerUsername(),
                    record.getResponse());
        }

        final List<RsvpOutputData.ResponseRow> rows =
                new ArrayList<>();

        for (String username : team.getPlayerUsernames()) {
            rows.add(new RsvpOutputData.ResponseRow(
                    username, saved.get(username)));
        }

        presenter.prepareSuccessView(new RsvpOutputData(
                "Team RSVP responses", rows));
    }

    private void loadPlayerResponse(Event event, User user) {
        RsvpRecord.Response response = null;

        for (RsvpRecord record
                : dao.getRsvpsForEvent(event.getEventId())) {
            if (user.getUsername().equals(
                    record.getPlayerUsername())) {
                response = record.getResponse();
                break;
            }
        }

        presenter.prepareSuccessView(new RsvpOutputData(
                "Your RSVP response",
                List.of(new RsvpOutputData.ResponseRow(
                        user.getUsername(), response))));
    }
}
