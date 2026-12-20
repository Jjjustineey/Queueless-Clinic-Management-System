import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public class ScheduleIntegrationTest {
    private static int passed;
    private static int failed;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    private static LocalDate nextDate(DayOfWeek day) {
        LocalDate date = LocalDate.now().plusDays(1);
        while (date.getDayOfWeek() != day) date = date.plusDays(1);
        return date;
    }

    public static void main(String[] args) throws Exception {
        WeeklyClinicSchedule schedule = new WeeklyClinicSchedule();
        check("Weekly policy recognizes all seven days",
                schedule.scheduleInformation().size() == 7
                && schedule.isAvailable(nextDate(DayOfWeek.MONDAY), LocalTime.of(8, 0))
                && schedule.isAvailable(nextDate(DayOfWeek.SATURDAY), LocalTime.of(10, 0))
                && schedule.isAvailable(nextDate(DayOfWeek.SUNDAY), LocalTime.of(10, 0)));
        check("Weekend policy rejects out-of-hours slots",
                !schedule.isAvailable(nextDate(DayOfWeek.SATURDAY), LocalTime.of(12, 0))
                && !schedule.isAvailable(nextDate(DayOfWeek.SUNDAY), LocalTime.of(7, 0)));

        List<Object> response = Main.scheduleResponse();
        check("Schedule API returns seven days", response.size() == 7);
        Map<?, ?> saturday = (Map<?, ?>) response.get(5);
        Map<?, ?> sunday = (Map<?, ?>) response.get(6);
        check("Schedule API exposes weekend hours and slots",
                "Saturday".equals(saturday.get("day"))
                && ("8:00 AM " + (char) 0x2013 + " 11:00 AM").equals(saturday.get("hours"))
                && List.of("8:00 AM", "9:00 AM", "10:00 AM")
                        .equals(saturday.get("slots"))
                && List.of("08:00", "09:00", "10:00")
                        .equals(saturday.get("slotValues"))
                && "Sunday".equals(sunday.get("day"))
                && ("8:00 AM " + (char) 0x2013 + " 11:00 AM").equals(sunday.get("hours"))
                && List.of("8:00 AM", "9:00 AM", "10:00 AM")
                        .equals(sunday.get("slots")));

        String frontend = Files.readString(Path.of("src/web/app.js"));
        String page = Files.readString(Path.of("src/web/index.html"));
        check("Frontend loads schedule data from the backend",
                frontend.contains("/api/schedules")
                && frontend.contains("scheduleForDate")
                && page.contains("id=\"clinicScheduleRows\""));
        check("Frontend no longer blocks weekend booking",
                !frontend.contains("Clinic is closed on weekends"));

        System.out.println("\nSchedule integration tests: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) System.exit(1);
    }
}
