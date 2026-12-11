import java.util.List;
import java.util.Map;

public interface WaitingTimeEstimator {
    int estimateMinutes(Map<String, Object> appointment, List<Object> appointments);
}
