public class LegalGuardianPatient extends Patient {
    public LegalGuardianPatient(String id, String fullName, String username,
                                String email, String mobile, String passwordHash,
                                String patientInfo) {
        super(id, fullName, username, email, mobile, passwordHash,
                patientInfo, "Legal Guardian");
    }

    @Override
    public int getQueuePriority() {
        return 0;
    }
}
