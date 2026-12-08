import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;

/** Sunday morning appointment rule added as a new policy class. */
public final class SundayClinicSchedule extends ClinicSchedule {
    public SundayClinicSchedule() {
        super("Sunday", EnumSet.of(DayOfWeek.SUNDAY),
                LocalTime.of(8, 0), LocalTime.of(12, 0),
                "12:00-13:00", "08:00,09:00,10:00,11:00");
    }
}