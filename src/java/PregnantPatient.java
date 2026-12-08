public class PregnantPatient extends Patient {
    public PregnantPatient(String id, String fullName, String username,
                           String email, String mobile, String passwordHash,
                           String patientInfo) {
        super(id, fullName, username, email, mobile, passwordHash,
                patientInfo, "Pregnant");
    }

    @Override
    public int getQueuePriority() {
        return 1;
    }
}
