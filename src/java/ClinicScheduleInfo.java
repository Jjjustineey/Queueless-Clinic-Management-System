import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

public record ClinicScheduleInfo(
        DayOfWeek day,
        LocalTime openingTime,
        LocalTime closingTime,
        String lunchBreak,
        List<LocalTime> availableSlots
) {
    public ClinicScheduleInfo {
        if (day == null) throw new NullPointerException("day");
        if (openingTime == null) throw new NullPointerException("openingTime");
        if (closingTime == null) throw new NullPointerException("closingTime");
        if (lunchBreak == null || lunchBreak.isBlank()) {
            throw new IllegalArgumentException("lunchBreak must not be blank");
        }
        if (availableSlots == null || availableSlots.isEmpty()) {
            throw new IllegalArgumentException("availableSlots must not be empty");
        }
        availableSlots = List.copyOf(availableSlots);
    }
}
