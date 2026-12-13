public class InterfaceConsistencyTest {
    private static int passed;
    private static int failed;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS: " + name);
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    public static void main(String[] args) {
        ClinicWorkflow swingApplication = new ClinicWorkflow();
        ClinicWorkflow consoleApplication = new ClinicWorkflow();

        swingApplication.run();
        consoleApplication.run();

        check("Swing and console receive the same shared workflow result",
                swingApplication.getMainFlowResult().equals(consoleApplication.getMainFlowResult()));
        check("Both workflows create the same appointment result",
                swingApplication.getAppointment().getAppointmentId().equals(
                        consoleApplication.getAppointment().getAppointmentId())
                        && swingApplication.getAppointment().getStatus()
                        == consoleApplication.getAppointment().getStatus());
        check("Both workflows create the same waiting queue result",
                swingApplication.getQueueEntry().getQueueNumber()
                        == consoleApplication.getQueueEntry().getQueueNumber()
                        && swingApplication.getQueueEntry().getStatus()
                        == consoleApplication.getQueueEntry().getStatus());

        String swingCall = swingApplication.callNext();
        String consoleCall = consoleApplication.callNext();
        check("Call-next results match",
                swingCall.equals(consoleCall));

        String swingComplete = swingApplication.completeConsultation();
        String consoleComplete = consoleApplication.completeConsultation();
        check("Completion results match",
                swingComplete.equals(consoleComplete)
                        && swingApplication.getAppointment().getStatus()
                        == consoleApplication.getAppointment().getStatus());

        System.out.println("\nInterface consistency tests: "
                + passed + " passed, " + failed + " failed.");
        if (failed > 0) System.exit(1);
    }
}
