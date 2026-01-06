import java.io.Serializable;

public class AuthResponse implements Serializable {
    private boolean success;
    private String message;
    private String role;
    private int userId;

    public AuthResponse(boolean success, String message, String role, int userId) {
        this.success = success;
        this.message = message;
        this.role = role;
        this.userId = userId;
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public String getRole() { return role; }
    public int getUserId() { return userId; }
}