public class PWDPatient extends Patient {

    public PWDPatient(String id, String fullName, String username,
                      String email, String mobile, String passwordHash,
                      String patientInfo) {

        super(id, fullName, username, email, mobile, passwordHash,
                patientInfo, "PWD Patient");
    }

    @Override
    public boolean hasQueuePriority() {
        return true;
    }
}