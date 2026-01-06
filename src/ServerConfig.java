import java.io.*;
import java.util.Properties;

public class ServerConfig {
    private Properties properties;
    private String configFile;

    public ServerConfig(String configFile) throws IOException {
        this.configFile = configFile;
        properties = new Properties();
        loadConfig();
    }

    private void loadConfig() throws IOException {
        try (InputStream input = new FileInputStream(configFile)) {
            properties.load(input);
        }
    }

    public void saveConfig() throws IOException {
        try (OutputStream output = new FileOutputStream(configFile)) {
            properties.store(output, "Server Configuration");
        }
    }

    public int getPort() {
        return Integer.parseInt(properties.getProperty("server.port", "2525"));
    }

    public void setPort(int port) {
        properties.setProperty("server.port", String.valueOf(port));
    }

    public int getMaxClients() {
        return Integer.parseInt(properties.getProperty("server.max_clients", "50"));
    }

    public String getDbUrl() {
        return properties.getProperty("db.url", "jdbc:mysql://127.0.0.1:3306/logistic");
    }

    public String getDbUser() {
        return properties.getProperty("db.user", "root");
    }

    public String getDbPassword() {
        return properties.getProperty("db.password", "");
    }

    public int getDbPoolSize() {
        return Integer.parseInt(properties.getProperty("db.pool.size", "10"));
    }

    public String getAppName() {
        return properties.getProperty("app.name", "Логистическая система");
    }

    public String getAppVersion() {
        return properties.getProperty("app.version", "1.0");
    }

    public Properties getProperties() {
        return properties;
    }

    public String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    public void setProperty(String key, String value) {
        properties.setProperty(key, value);
    }
}