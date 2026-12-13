import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;

/** Weekday appointments from 7:00 AM through 7:00 PM. */
public final class ExtendedHoursClinicSchedule extends ClinicSchedule {
    public ExtendedHoursClinicSchedule() {
        super("Monday-Friday (extended hours)",
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                LocalTime.of(7, 0), LocalTime.of(19, 0),
                "12:00-13:00",
                "07:00,08:00,09:00,10:00,11:00,13:00,14:00,15:00,16:00,17:00,18:00");
    }

    @Override
    public List<ClinicScheduleInfo> scheduleInformation() {
        return List.of(
                scheduleInformation(DayOfWeek.MONDAY),
                scheduleInformation(DayOfWeek.TUESDAY),
                scheduleInformation(DayOfWeek.WEDNESDAY),
                scheduleInformation(DayOfWeek.THURSDAY),
                scheduleInformation(DayOfWeek.FRIDAY)
        );
    }
}
