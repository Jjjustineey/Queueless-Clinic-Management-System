/** Creates the configured appointment-slot rule without coupling callers to a variant. */
public final class AppointmentSlotPolicies {
    private static final String POLICY_PROPERTY = "appointment.slot.policy";

    private AppointmentSlotPolicies() { }

    public static AppointmentSlotPolicy createConfigured() {
        String implementation = System.getProperty(POLICY_PROPERTY, WeeklyClinicSchedule.class.getName());
        try {
            Class<?> policyClass = Class.forName(implementation);
            Object policy = policyClass.getDeclaredConstructor().newInstance();
            if (!AppointmentSlotPolicy.class.isInstance(policy)) {
                throw new IllegalArgumentException(implementation + " does not implement AppointmentSlotPolicy");
            }
            return (AppointmentSlotPolicy) policy;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot create appointment slot policy: " + implementation, exception);
        }
    }
}
