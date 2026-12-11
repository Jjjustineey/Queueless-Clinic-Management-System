public class DemoNotificationDelivery implements NotificationDelivery {
    @Override
    public void deliver(String destination, String message) {
        System.err.println("[DEMO NOTIFICATION] Destination: " + destination
                + " | " + message);
    }
}
