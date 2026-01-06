import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

public class Command implements Serializable {
    private String type;
    private Map<String, String> data;

    public Command(String type) {
        this.type = type;
        this.data = new HashMap<>();
    }

    public Command(String type, Map<String, String> data) {
        this.type = type;
        this.data = data;
    }

    public String getType() { return type; }
    public Map<String, String> getData() { return data; }

    public void addData(String key, String value) {
        data.put(key, value);
    }
}