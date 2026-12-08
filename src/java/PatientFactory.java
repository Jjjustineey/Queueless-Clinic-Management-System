import java.util.Locale;

public final class PatientFactory {
    private PatientFactory() {}

    public static Patient create(String id, String fullName, String username,
                                 String email, String mobile, String passwordHash,
                                 String patientInfo, String category) {
        String normalized = category == null
                ? "" : category.trim().toLowerCase(Locale.ROOT);

        return switch (normalized) {
            case "regular patient" -> new RegularPatient(id, fullName, username,
                    email, mobile, passwordHash, patientInfo);
            case "pregnant" -> new PregnantPatient(id, fullName, username,
                    email, mobile, passwordHash, patientInfo);
            case "senior citizen" -> new SeniorCitizenPatient(id, fullName, username,
                    email, mobile, passwordHash, patientInfo);
            case "pwd" -> new PWDPatient(id, fullName, username,
                    email, mobile, passwordHash, patientInfo);
            case "legal guardian" -> new LegalGuardianPatient(id, fullName, username,
                    email, mobile, passwordHash, patientInfo);
            default -> new Patient(id, fullName, username, email, mobile,
                    passwordHash, patientInfo, category);
        };
    }
}
