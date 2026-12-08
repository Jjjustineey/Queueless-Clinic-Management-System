import java.time.LocalDate;
import java.time.LocalTime;

public class ClinicWorkflow {

    private record AppointmentSlot(LocalDate date, LocalTime time) { }

    public static void run() {
        System.out.println("\n===== CLINIC MAIN FLOW =====");

        Patient[] patientTypes = {
            PatientFactory.create("P001", "Juan Dela Cruz", "juan",
                    "juan@example.com", "09123456789", "demo-password-hash",
                    "20 years old", "Regular Patient"),
            PatientFactory.create("P002", "Mia Santos", "mia",
                    "mia@example.com", "09123456780", "demo-password-hash",
                    "Patient profile", "Pregnant"),
            PatientFactory.create("P003", "Rosa Cruz", "rosa",
                    "rosa@example.com", "09123456781", "demo-password-hash",
                    "Patient profile", "Senior Citizen"),
            PatientFactory.create("P004", "Noel Reyes", "noel",
                    "noel@example.com", "09123456782", "demo-password-hash",
                    "Patient profile", "PWD"),
            PatientFactory.create("P005", "Ana Lee", "ana",
                    "ana@example.com", "09123456783", "demo-password-hash",
                    "Patient profile", "Legal Guardian")
        };

        for (Patient patientType : patientTypes) {
            QueuePriorityPolicy priorityPolicy = patientType;
            System.out.println("Patient type: " + patientType.getCategory()
                    + " | queue priority: " + priorityPolicy.getQueuePriority());
        }

        Patient patient = patientTypes[0];
        User patientAccount = patient;
        System.out.println("\nRegistered account: " + patientAccount.getFullName()
                + " | role: " + patientAccount.getRole());

        ClinicStaff clinicStaff = new ClinicStaff(
                "ST001", "Pat Staff", "pat.staff", "staff@example.com",
                "09123456784", "demo-password-hash", "STAFF001");
        Doctor doctor = new Doctor(
                "D001", "Dr. Lee", "dr.lee", "doctor@example.com",
                "09123456785", "demo-password-hash", "STAFF002", "DOC001");
        System.out.println("Clinic staff: " + clinicStaff.getFullName()
                + " | role: " + clinicStaff.getRole());
        System.out.println("Assigned doctor: " + doctor.getFullName()
                + " | doctor ID: " + doctor.getDoctorId());

        PatientRecord patientRecord = new PatientRecord(
                "R001", patient.getPatientInfo());
        patient.attachPatientRecord(patientRecord);

        MedicalService service = new MedicalService(
                "MS001", "General Consultation", "General health consultation");
        AppointmentSlotPolicy schedule = AppointmentSlotPolicies.createConfigured();
        AppointmentSlot slot = findNextAvailableSlot(schedule);

        Appointment appointment = new Appointment(
                "A001", patient, service, schedule,
                slot.date(), slot.time(), false);
        appointment.assignDoctor(doctor);
        appointment.book();
        patient.bookAppointment(appointment);

        System.out.println("\nAppointment booked successfully!");
        System.out.println("Service: " + appointment.getMedicalService().getName());
        System.out.println("Date: " + appointment.getDate());
        System.out.println("Time: " + appointment.getTime());
        System.out.println("Doctor: " + appointment.getDoctor().getFullName());
        System.out.println("Appointment status: " + appointment.getStatus());

        QueueEntry queueEntry = new QueueEntry(
                1, 1, QueueStatus.WAITING, "1 Hour", patient, appointment);
        appointment.assignQueueEntry(queueEntry);
        patient.addQueueEntry(queueEntry);

        System.out.println("\nQueue entry created!");
        System.out.println("Queue Number: " + queueEntry.getQueueNumber());
        System.out.println("Queue Position: " + queueEntry.getQueuePosition());
        System.out.println("Queue Status: " + queueEntry.getStatus());
        System.out.println("Waiting Estimate: " + queueEntry.getWaitingEstimate());

        queueEntry.startChecking();
        System.out.println("\nQueue status after doctor starts: " + queueEntry.getStatus());
        appointment.updateStatus(AppointmentStatus.COMPLETED);
        patientRecord.addAppointment(appointment);

        System.out.println("Appointment status after consultation: " + appointment.getStatus());
        System.out.println("Queue status after consultation: " + queueEntry.getStatus());
        System.out.println("Patient record history: " + patientRecord.getAppointmentHistory());
        System.out.println("\n===== MAIN FLOW COMPLETED =====");
    }

    private static AppointmentSlot findNextAvailableSlot(AppointmentSlotPolicy schedule) {
        LocalDate firstDate = LocalDate.now().plusDays(1);
        for (int dayOffset = 0; dayOffset < 366; dayOffset++) {
            LocalDate date = firstDate.plusDays(dayOffset);
            for (int hour = 0; hour < 24; hour++) {
                LocalTime time = LocalTime.of(hour, 0);
                if (schedule.isAvailable(date, time)) {
                    return new AppointmentSlot(date, time);
                }
            }
        }
        throw new IllegalStateException("No appointment slots are available in the next year.");
    }
}