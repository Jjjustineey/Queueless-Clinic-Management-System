import java.util.Scanner;

public class ClinicConsole {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        ClinicWorkflow app = new ClinicWorkflow();
        boolean running = true;

        while (running) {
            System.out.println("\n====================================");
            System.out.println("         QUEUELESS CLINIC");
            System.out.println("====================================");
            System.out.println("[1] Run Main Clinic Flow");
            System.out.println("[2] Staff View");
            System.out.println("[3] Call Next Patient");
            System.out.println("[4] Complete Consultation");
            System.out.println("[5] Exit");
            System.out.print("Enter your choice: ");

            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> app.run();
                case "2" -> System.out.println(app.staffView());
                case "3" -> System.out.println(app.callNext());
                case "4" -> System.out.println(app.completeConsultation());
                case "5" -> {
                    System.out.println("Program terminated.");
                    running = false;
                }
                default -> System.out.println("Invalid choice.");
            }
        }

        scanner.close();
    }
}