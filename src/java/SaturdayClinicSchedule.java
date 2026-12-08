import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;

/** Saturday morning appointments from 8:00 AM through 12:00 PM. */
public final class SaturdayClinicSchedule extends ClinicSchedule {
    public SaturdayClinicSchedule() {
        super("Saturday", EnumSet.of(DayOfWeek.SATURDAY),
                LocalTime.of(8, 0), LocalTime.of(12, 0),
                "12:00-13:00", "08:00,09:00,10:00,11:00");
    }
}
