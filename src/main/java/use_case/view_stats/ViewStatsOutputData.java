package use_case.view_stats;

/** Attendance counts and the calculated attendance rate. */
public final class ViewStatsOutputData {

    private final int present;
    private final int absent;
    private final int excused;
    private final double attendanceRate;

    public ViewStatsOutputData(int present, int absent,
            int excused, double attendanceRate) {
        this.present = present;
        this.absent = absent;
        this.excused = excused;
        this.attendanceRate = attendanceRate;
    }

    public int getPresent() {
        return present;
    }

    public int getAbsent() {
        return absent;
    }

    public int getExcused() {
        return excused;
    }

    public double getAttendanceRate() {
        return attendanceRate;
    }
}
