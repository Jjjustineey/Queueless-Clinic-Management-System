import java.util.Map;
import java.util.Locale;
import java.util.function.Function;

public final class PatientFactory {
    private record PatientDetails(String id, String fullName, String username,
                                  String email, String mobile, String passwordHash,
                                  String patientInfo, String category) {}

    private static final Map<String, Function<PatientDetails, Patient>> CREATORS = Map.of(
        "regular patient", details -> new RegularPatient(details.id(), details.fullName(),
                details.username(), details.email(), details.mobile(),
                details.passwordHash(), details.patientInfo()),
        "pregnant", details -> new PregnantPatient(details.id(), details.fullName(),
                details.username(), details.email(), details.mobile(),
                details.passwordHash(), details.patientInfo()),
        "senior citizen", details -> new SeniorCitizenPatient(details.id(), details.fullName(),
                details.username(), details.email(), details.mobile(),
                details.passwordHash(), details.patientInfo()),
        "pwd", details -> new PWDPatient(details.id(), details.fullName(),
                details.username(), details.email(), details.mobile(),
                details.passwordHash(), details.patientInfo()),
        "legal guardian", details -> new LegalGuardianPatient(details.id(), details.fullName(),
                details.username(), details.email(), details.mobile(),
                details.passwordHash(), details.patientInfo())
    );

    private PatientFactory() {}

    public static Patient create(String id, String fullName, String username,
                                 String email, String mobile, String passwordHash,
                                 String patientInfo, String category) {
        String normalized = category == null
                ? "" : category.trim().toLowerCase(Locale.ROOT);
        PatientDetails details = new PatientDetails(id, fullName, username, email,
                mobile, passwordHash, patientInfo, category);
        return CREATORS.getOrDefault(normalized,
                fallback -> new Patient(fallback.id(), fallback.fullName(),
                        fallback.username(), fallback.email(), fallback.mobile(),
                        fallback.passwordHash(), fallback.patientInfo(), fallback.category()))
                .apply(details);
    }
}