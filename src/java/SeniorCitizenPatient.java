public class SeniorCitizenPatient extends Patient {

    public SeniorCitizenPatient(String id, String fullName, String username,
                                String email, String mobile, String passwordHash,
                                String patientInfo) {

        super(id, fullName, username, email, mobile, passwordHash,
                patientInfo, "Senior Citizen");
    }

    @Override
    public boolean hasQueuePriority() {
        return true;
    }
}