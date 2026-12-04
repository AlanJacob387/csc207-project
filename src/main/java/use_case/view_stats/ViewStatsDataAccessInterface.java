package use_case.view_stats;

import java.util.List;

import entity.AttendanceRecord;
import entity.Event;
import entity.User;

public interface ViewStatsDataAccessInterface {
    User get(String username);
    List<AttendanceRecord> getAttendanceForPlayer(String username);
    Event getEvent(String eventId);
}
