package use_case.edit_attendance;
import entity.AttendanceRecord;
import entity.Event;
import entity.Team;
import entity.User;
public interface EditAttendanceDataAccessInterface {
 User get(String username);
 Event getEvent(String eventId);
 Team getTeam(String teamId);
 AttendanceRecord getAttendanceRecord(String eventId, String username);
 void updateAttendanceRecord(AttendanceRecord record);
}
