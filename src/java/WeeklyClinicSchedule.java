import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Composes the clinic's weekday and weekend policies into one weekly schedule. */
public final class WeeklyClinicSchedule implements AppointmentSlotPolicy {
    private final List<ClinicSchedule> policies;
    private final List<ClinicScheduleInfo> scheduleInformation;

    public WeeklyClinicSchedule() {
        ClinicSchedule weekdays = new ExtendedHoursClinicSchedule();
        ClinicSchedule saturday = new SaturdayClinicSchedule();
        ClinicSchedule sunday = new SundayClinicSchedule();
        policies = List.of(weekdays, saturday, sunday);

        List<ClinicScheduleInfo> information = new ArrayList<>();
        for (DayOfWeek day : List.of(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
        )) {
            information.add(weekdays.scheduleInformation(day));
        }
        information.add(saturday.scheduleInformation(DayOfWeek.SATURDAY));
        information.add(sunday.scheduleInformation(DayOfWeek.SUNDAY));
        scheduleInformation = List.copyOf(information);
    }

    @Override
    public boolean isAvailable(LocalDate date, LocalTime time) {
        return policies.stream().anyMatch(policy -> policy.isAvailable(date, time));
    }

    @Override
    public void validateAppointmentSlot(LocalDate date, LocalTime time) {
        if (!isAvailable(date, time)) {
            throw new IllegalArgumentException(
                    "Appointments are available only during the configured weekly clinic schedule"
            );
        }
    }

    @Override
    public List<ClinicScheduleInfo> scheduleInformation() {
        return scheduleInformation;
    }
}
