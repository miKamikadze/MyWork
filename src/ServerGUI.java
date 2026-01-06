import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerGUI extends JFrame {
    private JButton startButton, stopButton, configButton;
    private JTextArea logArea;
    private ServerSocket serverSocket;
    private boolean isRunning = false;
    private Connection dbConnection;
    private ServerConfig config;
    private ExecutorService threadPool;

    private JTextField portField, dbUrlField, dbUserField, dbPasswordField;

    public ServerGUI() {
        setTitle("Сервер логистической системы");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(600, 500);
        setLocationRelativeTo(null);

        try {
            config = new ServerConfig("config.properties");
            initComponents();
            setupLayout();
            loadConfigToForm();
            log("Конфигурация загружена из config.properties");
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Ошибка загрузки конфигурации: " + e.getMessage() + "\nБудет создан файл по умолчанию.", "Ошибка", JOptionPane.ERROR_MESSAGE);
            createDefaultConfig();
        }

        log("Сервер готов к запуску. Текущий порт: " + config.getPort());
    }

    private void createDefaultConfig() {
        try {
            config = new ServerConfig("config.properties");
            config.saveConfig();
            log("Создан файл конфигурации по умолчанию: config.properties");
        } catch (IOException e) {
            log("Ошибка создания конфигурации: " + e.getMessage());
        }
    }

    private void initComponents() {
        startButton = new JButton("Запустить сервер");
        stopButton = new JButton("Остановить сервер");
        configButton = new JButton("Настройки");
        stopButton.setEnabled(false);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("Monospaced", Font.PLAIN, 12));

        portField = new JTextField(10);
        dbUrlField = new JTextField(30);
        dbUserField = new JTextField(15);
        dbPasswordField = new JPasswordField(15);

        startButton.addActionListener(e -> startServer());
        stopButton.addActionListener(e -> stopServer());
        configButton.addActionListener(e -> showConfigDialog());
    }

    private void setupLayout() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        buttonPanel.add(startButton);
        buttonPanel.add(stopButton);
        buttonPanel.add(configButton);

        JScrollPane logScrollPane = new JScrollPane(logArea);
        logScrollPane.setBorder(BorderFactory.createTitledBorder("Лог сервера"));

        mainPanel.add(buttonPanel, BorderLayout.NORTH);
        mainPanel.add(logScrollPane, BorderLayout.CENTER);

        setContentPane(mainPanel);
    }

    private void loadConfigToForm() {
        portField.setText(String.valueOf(config.getPort()));
        dbUrlField.setText(config.getDbUrl());
        dbUserField.setText(config.getDbUser());
        dbPasswordField.setText(config.getDbPassword());
    }

    private void showConfigDialog() {
        JDialog configDialog = new JDialog(this, "Настройки сервера", true);
        configDialog.setSize(500, 300);
        configDialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        loadConfigToForm();

        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("Порт сервера:"), gbc);
        gbc.gridx = 1;
        panel.add(portField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("URL базы данных:"), gbc);
        gbc.gridx = 1;
        panel.add(dbUrlField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        panel.add(new JLabel("Пользователь БД:"), gbc);
        gbc.gridx = 1;
        panel.add(dbUserField, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        panel.add(new JLabel("Пароль БД:"), gbc);
        gbc.gridx = 1;
        panel.add(dbPasswordField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton saveButton = new JButton("Сохранить");
        JButton cancelButton = new JButton("Отмена");

        saveButton.addActionListener(e -> {
            try {
                config.setPort(Integer.parseInt(portField.getText()));
                config.setProperty("db.url", dbUrlField.getText());
                config.setProperty("db.user", dbUserField.getText());
                config.setProperty("db.password", new String(((JPasswordField)dbPasswordField).getPassword()));
                config.saveConfig();
                log("Конфигурация сохранена");
                configDialog.dispose();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(configDialog, "Порт должен быть числом", "Ошибка", JOptionPane.ERROR_MESSAGE);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(configDialog, "Ошибка сохранения: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelButton.addActionListener(e -> configDialog.dispose());

        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0; gbc.gridy = 4;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.CENTER;
        panel.add(buttonPanel, gbc);

        configDialog.add(panel);
        configDialog.setVisible(true);
    }

    private void startServer() {
        if (isRunning) {
            log("Сервер уже запущен");
            return;
        }

        try {
            log("Подключение к базе данных...");
            String dbUrl = config.getDbUrl();
            String dbUser = config.getDbUser();
            String dbPassword = config.getDbPassword();

            dbConnection = DriverManager.getConnection(dbUrl, dbUser, dbPassword);
            log("Подключение к БД установлено: " + dbUrl);

            threadPool = Executors.newFixedThreadPool(config.getMaxClients());

            int port = config.getPort();
            serverSocket = new ServerSocket(port);
            isRunning = true;

            startButton.setEnabled(false);
            stopButton.setEnabled(true);
            configButton.setEnabled(false);

            log("=== Сервер запущен ===");
            log("Порт: " + port);
            log("Макс. клиентов: " + config.getMaxClients());
            log("База данных: " + dbUrl);
            log("Ожидание подключений...");

            new Thread(() -> {
                while (isRunning) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        log("Клиент подключен: " + clientSocket.getInetAddress());
                        threadPool.execute(new ClientHandler(clientSocket, dbConnection));
                    } catch (IOException e) {
                        if (isRunning) {
                            log("Ошибка при подключении: " + e.getMessage());
                        }
                    }
                }
            }, "Server-Acceptor").start();

        } catch (SQLException e) {
            log("Ошибка подключения к БД: " + e.getMessage());
            JOptionPane.showMessageDialog(this, "Не удалось подключиться к базе данных:\n" + e.getMessage(), "Ошибка БД", JOptionPane.ERROR_MESSAGE);
            stopServer();
        } catch (IOException e) {
            log("Ошибка запуска сервера: " + e.getMessage());
            JOptionPane.showMessageDialog(this, "Не удалось запустить сервер на порту " + config.getPort() + ":\n" + e.getMessage(), "Ошибка запуска", JOptionPane.ERROR_MESSAGE);
            stopServer();
        }
    }

    private void stopServer() {
        if (!isRunning) {
            log("Сервер уже остановлен");
            return;
        }

        isRunning = false;
        log("Остановка сервера...");

        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }

            if (threadPool != null) {
                threadPool.shutdown();
            }

            if (dbConnection != null && !dbConnection.isClosed()) {
                dbConnection.close();
            }

            startButton.setEnabled(true);
            stopButton.setEnabled(false);
            configButton.setEnabled(true);

            log("=== Сервер остановлен ===");
            log("Все ресурсы освобождены");

        } catch (Exception e) {
            log("Ошибка остановки: " + e.getMessage());
        }
    }

    private void log(String message) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date());
            logArea.append("[" + timestamp + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    public static void main(String[] args) {
        String configFile = "config.properties";
        if (args.length > 0) {
            configFile = args[0];
        }

        SwingUtilities.invokeLater(() -> {
            try {
                new ServerGUI().setVisible(true);
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "Ошибка запуска сервера: " + e.getMessage(), "Критическая ошибка", JOptionPane.ERROR_MESSAGE);
                e.printStackTrace();
            }
        });
    }
}