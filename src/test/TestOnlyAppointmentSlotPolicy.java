import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/** Test-only policy proving schedules can be added without production changes. */
public final class TestOnlyAppointmentSlotPolicy implements AppointmentSlotPolicy {
    @Override
    public boolean isAvailable(LocalDate date, LocalTime time) {
        return date != null && time != null
                && date.getDayOfWeek() == DayOfWeek.WEDNESDAY
                && time.equals(LocalTime.of(18, 0));
    }

    @Override
    public void validateAppointmentSlot(LocalDate date, LocalTime time) {
        if (!isAvailable(date, time)) {
            throw new IllegalArgumentException("Only Wednesday at 18:00 is available.");
        }
    }
}
