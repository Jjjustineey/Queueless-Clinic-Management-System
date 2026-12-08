import java.time.LocalDate;
import java.time.LocalTime;

public interface AppointmentSlotPolicy {
    boolean isAvailable(LocalDate date, LocalTime time);
    void validateAppointmentSlot(LocalDate date, LocalTime time);
}