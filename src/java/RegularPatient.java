public class RegularPatient extends Patient {

    public RegularPatient(String id, String fullName, String username,
                          String email, String mobile, String passwordHash,
                          String patientInfo) {

        super(id, fullName, username, email, mobile, passwordHash,
                patientInfo, "Regular Patient");
    }

    @Override
    public boolean hasQueuePriority() {
        return false;
    }
}