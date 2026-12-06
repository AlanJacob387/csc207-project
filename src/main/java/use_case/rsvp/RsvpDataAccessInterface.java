package use_case.rsvp;
import java.util.List;
import entity.Event;
import entity.RsvpRecord;
import entity.Team;
import entity.User;
public interface RsvpDataAccessInterface {
 User get(String username);
 Event getEvent(String eventId);
 Team getTeam(String teamId);
 void saveRsvp(RsvpRecord record);
 List<RsvpRecord> getRsvpsForEvent(String eventId);
}
