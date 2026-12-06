package use_case.list_available_events;

import java.util.List;

import entity.Event;
import entity.Team;
import entity.User;

/** The reads needed to list events for the signed-in user. */
public interface ListAvailableEventsDataAccessInterface {
    User get(String username);

    List<Event> getAllEvents();

    Team getTeam(String teamId);
}
