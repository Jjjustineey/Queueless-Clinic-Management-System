import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface AppointmentSlotPolicy {
    boolean isAvailable(LocalDate date, LocalTime time);
    void validateAppointmentSlot(LocalDate date, LocalTime time);

    default List<ClinicScheduleInfo> scheduleInformation() {
        return List.of();
    }
}