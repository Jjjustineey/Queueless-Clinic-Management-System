import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

public class ClinicWorkflow {
    private record AppointmentSlot(LocalDate date, LocalTime time) { }

    private Patient patient;
    private Doctor doctor;
    private ClinicStaff clinicStaff;
    private PatientRecord patientRecord;
    private Appointment appointment;
    private QueueEntry queueEntry;
    private MedicalService medicalService;
    private AppointmentSlotPolicy appointmentSlotPolicy;
    private boolean started;
    private String mainFlowResult;

    public void run() {
        if (started) {
            throw new IllegalStateException("The clinic flow is already running. Use Staff View to check its status.");
        }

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

        patient = patientTypes[0];
        clinicStaff = new ClinicStaff(
                "ST001", "Pat Staff", "pat.staff", "staff@example.com",
                "09123456784", "demo-password-hash", "STAFF001");
        doctor = new Doctor(
                "D001", "Dr. Lee", "dr.lee", "doctor@example.com",
                "09123456785", "demo-password-hash", "STAFF002", "DOC001");
        patientRecord = new PatientRecord("R001", patient.getPatientInfo());
        patient.attachPatientRecord(patientRecord);

        medicalService = new MedicalService(
                "MS001", "General Consultation", "General health consultation");
        appointmentSlotPolicy = AppointmentSlotPolicies.createConfigured();
        AppointmentSlot slot = findNextAvailableSlot(appointmentSlotPolicy);

        appointment = new Appointment(
                "A001", patient, medicalService, appointmentSlotPolicy,
                slot.date(), slot.time(), false);
        appointment.assignDoctor(doctor);
        appointment.book();
        patient.bookAppointment(appointment);

        queueEntry = new QueueEntry(
                1, 1, QueueStatus.WAITING, "1 Hour", patient, appointment);
        appointment.assignQueueEntry(queueEntry);
        patient.addQueueEntry(queueEntry);
        started = true;
        mainFlowResult = "===== CLINIC MAIN FLOW =====\n"
                + "Registered account: " + patient.getFullName()
                + " | role: " + patient.getRole() + "\n"
                + "Patient category: " + patient.getCategory() + "\n"
                + "Appointment: " + appointment.getAppointmentId()
                + " | service: " + medicalService.getName()
                + " | doctor: " + doctor.getFullName()
                + " | date: " + slot.date()
                + " | time: " + slot.time()
                + " | status: " + appointment.getStatus() + "\n"
                + "Queue: Q" + queueEntry.getQueueNumber()
                + " | status: " + queueEntry.getStatus()
                + "\nMain flow ready for staff processing.";
    }

    public String getMainFlowResult() {
        if (!started || mainFlowResult == null) {
            throw new IllegalStateException("No clinic records are loaded. Run the main flow first.");
        }
        return mainFlowResult;
    }

    public String staffView() {
        if (!started) throw new IllegalStateException("No clinic records are loaded. Run the main flow first.");

        StringBuilder view = new StringBuilder();
        view.append("===== STAFF VIEW =====\n")
                .append("Staff: ").append(clinicStaff.getFullName())
                .append(" | role: ").append(clinicStaff.getRole()).append('\n')
                .append("Appointments: ").append(patient.getAppointments().size()).append('\n')
                .append("Queue entries: ").append(patient.getQueueEntries().size()).append('\n');

        for (Appointment current : patient.getAppointments()) {
            QueueEntry queue = current.getQueueEntry();
            view.append("Appointment ").append(current.getAppointmentId())
                    .append(" | patient: ").append(current.getPatient().getFullName())
                    .append(" | service: ").append(current.getMedicalService().getName())
                    .append(" | doctor: ").append(current.getDoctor().getFullName())
                    .append(" | appointment status: ").append(current.getStatus())
                    .append(" | queue: Q").append(queue.getQueueNumber())
                    .append(" (").append(queue.getStatus()).append(")\n");
        }

        view.append("Patient record history: ")
                .append(patientRecord.getAppointmentHistory().isBlank()
                        ? "No completed appointments yet."
                        : patientRecord.getAppointmentHistory());
        return view.toString();
    }

    public String callNext() {
        if (!started || queueEntry == null) throw new IllegalStateException("Run the main flow before calling a patient.");
        if (queueEntry.getStatus() == QueueStatus.CHECKING) {
            throw new IllegalStateException("The patient is already being checked.");
        }
        if (queueEntry.getStatus() != QueueStatus.WAITING) {
            throw new IllegalStateException("There are no waiting patients to call.");
        }
        queueEntry.startChecking();
        return "Called Q" + queueEntry.getQueueNumber() + " for checking.";
    }

    public String completeConsultation() {
        if (!started || appointment == null || queueEntry == null) {
            throw new IllegalStateException("Run the main flow before completing a consultation.");
        }
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new IllegalStateException("This appointment has already been completed.");
        }
        if (queueEntry.getStatus() != QueueStatus.CHECKING) {
            throw new IllegalStateException("Call the waiting patient before completing the consultation.");
        }
        appointment.updateStatus(AppointmentStatus.COMPLETED);
        patientRecord.addAppointment(appointment);
        return "Appointment " + appointment.getAppointmentId()
                + " and queue Q" + queueEntry.getQueueNumber() + " marked completed.";
    }

    public boolean isStarted() {
        return started;
    }

    public Patient getPatient() {
        return patient;
    }

    public PatientRecord getPatientRecord() {
        return patientRecord;
    }

    public Appointment getAppointment() {
        return appointment;
    }

    public List<Appointment> getAppointments() {
        if (!started || patient == null) return Collections.emptyList();
        return patient.getAppointments();
    }

    public QueueEntry getQueueEntry() {
        return queueEntry;
    }

    public List<QueueEntry> getQueueEntries() {
        if (!started || patient == null) return Collections.emptyList();
        return patient.getQueueEntries();
    }

    public ClinicStaff getClinicStaff() {
        return clinicStaff;
    }

    public Doctor getDoctor() {
        return doctor;
    }

    public MedicalService getMedicalService() {
        return medicalService;
    }

    public AppointmentSlotPolicy getAppointmentSlotPolicy() {
        return appointmentSlotPolicy;
    }

    private static AppointmentSlot findNextAvailableSlot(AppointmentSlotPolicy schedule) {
        LocalDate firstDate = LocalDate.now().plusDays(1);
        for (int dayOffset = 0; dayOffset < 366; dayOffset++) {
            LocalDate date = firstDate.plusDays(dayOffset);
            for (int hour = 0; hour < 24; hour++) {
                LocalTime time = LocalTime.of(hour, 0);
                if (schedule.isAvailable(date, time)) return new AppointmentSlot(date, time);
            }
        }
        throw new IllegalStateException("No appointment slots are available in the next year.");
    }
}