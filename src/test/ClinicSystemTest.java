
import java.time.LocalDate;

/** Lightweight tests for the QueueLess Clinic prototype (no external test library needed).
 * Compile with Main.java and run this class to see the checks.
 */
public class ClinicSystemTest {
    private static int passed = 0, failed = 0;
    private static String nextDate(java.time.DayOfWeek day) {
        java.time.LocalDate date = java.time.LocalDate.now().plusDays(1);
        while (date.getDayOfWeek() != day) date = date.plusDays(1);
        return date.toString();
    }
    private static void check(String name, boolean condition) {
        if (condition) { passed++; System.out.println("PASS: " + name); }
        else { failed++; System.out.println("FAIL: " + name); }
    }
    public static void main(String[] args) {
        check("Admin role aliases normalize to admin",
                Main.normalizeRole("admin").equals("admin")
                && Main.normalizeRole("staff").equals("admin")
                && Main.normalizeRole("CLINIC_STAFF").equals("admin"));
        check("Legacy staff records can be distinguished at login",
                Main.legacyStaffRole("staff") && Main.legacyStaffRole("CLINIC_STAFF"));
        check("Doctor role remains distinct", Main.normalizeRole("DOCTOR").equals("doctor"));
        check("Patient role remains distinct", Main.normalizeRole("patient").equals("patient"));
        check("Unknown role is rejected", Main.normalizeRole("superuser").isEmpty());
        check("Doctor is authorized for staff routes", Main.staff(Main.obj("role", "doctor")));
        check("Unknown role has no staff access", !Main.staff(Main.obj("role", "superuser")));
        check("Only explicit Admin role can create staff accounts",
                Main.admin(Main.obj("role", "admin"))
                && !Main.admin(Main.obj("role", "doctor"))
                && !Main.admin(Main.obj("role", "staff")));
        // Weekday/date checks
        String monday = nextDate(java.time.DayOfWeek.MONDAY);
        String friday = nextDate(java.time.DayOfWeek.FRIDAY);
        String saturday = nextDate(java.time.DayOfWeek.SATURDAY);
        String sunday = nextDate(java.time.DayOfWeek.SUNDAY);
        check("Monday date accepted for a slot", Main.validSlot(monday, "08:00"));
        check("Friday date accepted for a slot", Main.validSlot(friday, "16:00"));
        check("Saturday schedule is recognized", Main.validSlot(saturday, "08:00"));
        check("Sunday schedule is recognized", Main.validSlot(sunday, "08:00"));
        check("Saturday valid slot accepted", Main.validSlot(saturday, "10:00"));
        check("Sunday valid slot accepted", Main.validSlot(sunday, "10:00"));
        check("Saturday invalid slot rejected", !Main.validSlot(saturday, "12:00"));
        check("Sunday invalid slot rejected", !Main.validSlot(sunday, "12:00"));
        check("Past date rejected", !Main.validSlot(
                java.time.LocalDate.now().minusDays(1).toString(), "08:00"));
        check("Malformed date rejected", !Main.validSlot("not-a-date", "08:00"));

        // Clinic schedule checks: only listed hourly start times are permitted.
        String[] allowed = {"08:00", "09:00", "10:00", "11:00", "13:00", "14:00", "15:00", "16:00"};
        for (String time : allowed) check("Allowed appointment time " + time, Main.validSlot(monday, time));
        check("11:00 morning slot accepted", Main.validSlot(monday, "11:00"));
        check("12:00 lunch slot rejected", !Main.validSlot(monday, "12:00"));
        check("12:30 lunch time rejected", !Main.validSlot(monday, "12:30"));
        check("17:00 extended-hours appointment start accepted", Main.validSlot(monday, "17:00"));
        check("Minutes not on an hourly slot rejected", !Main.validSlot(monday, "08:30"));

        // Password hashes use a random salt, so verify passwords instead of
        // expecting repeated hashes to have the same text.
        java.util.Map<String, Object> user = Main.obj(
            "password", Main.hash("test-password")
        );
        check("Correct password verifies", Main.verifyPassword(user, "test-password"));
        check("Different password is rejected", !Main.verifyPassword(user, "other-password"));
        check("Hash is not plaintext", !user.get("password").equals("test-password"));

        System.out.println("\nTest summary: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) System.exit(1);
    }
}

