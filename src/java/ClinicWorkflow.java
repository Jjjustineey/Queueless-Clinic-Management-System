
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;

public class ClinicWorkflow {

    public static void run() {

        System.out.println("\n===== CLINIC MAIN FLOW =====");

        // 1. Create all patient types
        Patient[] patients = {
            new RegularPatient(
                "P001", "Juan Dela Cruz", "juan",
                "juan@example.com", "09123456789",
                "demo-password-hash", "20 years old"
            ),

            new SeniorCitizenPatient(
                "P002", "Pedro Santos", "pedro",
                "pedro@example.com", "09123456780",
                "demo-password-hash", "65 years old"
            ),

            new PregnantPatient(
                "P003", "Maria Reyes", "maria",
                "maria@example.com", "09123456781",
                "demo-password-hash", "Pregnant"
            ),

            new PWDPatient(
                "P004", "Ana Cruz", "ana",
                "ana@example.com", "09123456782",
                "demo-password-hash", "PWD"
            )
        };

        // 2. Display patient types and queue priorities
        System.out.println("\n===== PATIENT QUEUE PRIORITIES =====");

        for (Patient p : patients) {
            System.out.println(
                p.getClass().getSimpleName()
                + " - " + p.getFullName()
                + " - Queue Priority: "
                + (p.hasQueuePriority() ? "YES" : "NO")
            );
        }

        // 3. Select patient for appointment
        Patient patient = patients[0];

        System.out.println("\nPatient selected: " + patient.getFullName());

        // 4. Select medical service
        MedicalService service = new MedicalService(
            "MS001",
            "General Consultation",
            "General health consultation"
        );

        System.out.println("Selected service: " + service.getName());

        // 5. Set clinic schedule
        ClinicSchedule schedule = new ClinicSchedule();

        LocalDate appointmentDate = LocalDate.now()
            .with(TemporalAdjusters.next(DayOfWeek.MONDAY));

        LocalTime appointmentTime = LocalTime.of(9, 0);

        // 6. Create and book appointment
        Appointment appointment = new Appointment(
            "A001",
            patient,
            service,
            schedule,
            appointmentDate,
            appointmentTime,
            false
        );

        appointment.book();
        patient.bookAppointment(appointment);

        System.out.println("\nAppointment booked successfully!");
        System.out.println("Date: " + appointment.getDate());
        System.out.println("Time: " + appointment.getTime());
        System.out.println("Status: " + appointment.getStatus());

        // 7. Create queue entry
        QueueEntry queueEntry = new QueueEntry(
            1,
            1,
            QueueStatus.WAITING,
            "1 Hour",
            patient,
            appointment
        );

        appointment.assignQueueEntry(queueEntry);

        System.out.println("\nQueue entry created!");
        System.out.println("Queue Number: " + queueEntry.getQueueNumber());
        System.out.println("Queue Position: " + queueEntry.getQueuePosition());
        System.out.println("Queue Status: " + queueEntry.getStatus());
        System.out.println("Waiting Estimate: " + queueEntry.getWaitingEstimate());

        // 8. Add patient to queue record
        patient.addQueueEntry(queueEntry);

        System.out.println("\n===== MAIN FLOW COMPLETED =====");
    }
}
