import java.util.List;
import java.util.Map;

public class QueueWaitingTimeEstimator implements WaitingTimeEstimator {
    private final int regularMinutes;
    private final int priorityMinutes;

    public QueueWaitingTimeEstimator() {
        this(30, 20);
    }

    public QueueWaitingTimeEstimator(int regularMinutes, int priorityMinutes) {
        this.regularMinutes = regularMinutes;
        this.priorityMinutes = priorityMinutes;
    }

    @Override
    public int estimateMinutes(Map<String, Object> appointment, List<Object> appointments) {
        int ahead = 0;
        int targetPriority = priority(appointment);
        for (Object item : appointments) {
            Map<String, Object> candidate = Main.map(item);
            if (!appointment.get("date").equals(candidate.get("date"))) continue;
            String status = Main.s(candidate.get("status"));
            if (!status.equals("Waiting") && !status.equals("Checking")) continue;
            int candidateQueue = integer(candidate, "queue");
            int targetQueue = integer(appointment, "queue");
            if (candidateQueue > 0 && candidateQueue < targetQueue) {
                ahead++;
            }
        }
        int minutesPerPatient = targetPriority > 0 ? priorityMinutes : regularMinutes;
        return ahead * minutesPerPatient;
    }

    private int priority(Map<String, Object> appointment) {
        Object value = appointment.get("priority");
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private int integer(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }
}
