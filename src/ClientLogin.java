import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.Socket;

public class ClientLogin extends JFrame {
    private JTextField usernameField;
    private JPasswordField passwordField;
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 2525;

    public ClientLogin() {
        setTitle("Логистическая система - Вход");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(400, 300);
        setLocationRelativeTo(null);
        initComponents();
    }

    private void initComponents() {
        usernameField = new JTextField(20);
        passwordField = new JPasswordField(20);
        JButton loginButton = new JButton("Войти");
        JButton exitButton = new JButton("Выход");

        loginButton.addActionListener(e -> performLogin());
        passwordField.addActionListener(e -> performLogin());
        exitButton.addActionListener(e -> System.exit(0));

        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = 2;
        mainPanel.add(new JLabel("Логин:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 2;
        mainPanel.add(usernameField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        mainPanel.add(new JLabel("Пароль:"), gbc);

        gbc.gridx = 1;
        gbc.gridy = 3;
        mainPanel.add(passwordField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 10));
        buttonPanel.add(loginButton);
        buttonPanel.add(exitButton);

        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.CENTER;
        mainPanel.add(buttonPanel, gbc);

        gbc.gridy = 5;

        setContentPane(mainPanel);
    }

    private void performLogin() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword()).trim();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Введите логин и пароль");
            return;
        }

        try {
            Socket socket = new Socket(SERVER_HOST, SERVER_PORT);
            ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream());
            ObjectInputStream input = new ObjectInputStream(socket.getInputStream());

            output.writeObject(new AuthRequest(username, password));
            output.flush();

            AuthResponse response = (AuthResponse) input.readObject();

            if (response.isSuccess()) {
                String role = response.getRole();

                switch (role) {
                    case "ADMIN":
                        openAdminWindow(response.getUserId(), socket, input, output);
                        this.dispose();
                        break;
                    case "STOREKEEPER":
                        openStorekeeperWindow(response.getUserId(), socket, input, output);
                        this.dispose();
                        break;
                    case "EMPLOYEE":
                        openEmployeeWindow(response.getUserId(), socket, input, output);
                        this.dispose();
                        break;
                    default:
                        showError("Неизвестная роль пользователя: " + role);
                        socket.close();
                }
            } else {
                showError(response.getMessage());
                socket.close();
            }
        } catch (IOException e) {
            showError("Не удалось подключиться к серверу. Проверьте:\n1. Сервер запущен\n2. Сетевые настройки\n3. Порт " + SERVER_PORT + " доступен\n\nОшибка: " + e.getMessage());
        } catch (ClassNotFoundException e) {
            showError("Ошибка при обработке ответа сервера");
        }
    }

    private void openAdminWindow(int userId, Socket socket, ObjectInputStream input, ObjectOutputStream output) {
        SwingUtilities.invokeLater(() -> new AdminWindow(userId, socket, input, output).setVisible(true));
    }

    private void openStorekeeperWindow(int userId, Socket socket, ObjectInputStream input, ObjectOutputStream output) {
        SwingUtilities.invokeLater(() -> new StorekeeperWindow(userId, socket, input, output).setVisible(true));
    }

    private void openEmployeeWindow(int userId, Socket socket, ObjectInputStream input, ObjectOutputStream output) {
        SwingUtilities.invokeLater(() -> new EmployeeWindow(userId, socket, input, output).setVisible(true));
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        SwingUtilities.invokeLater(() -> new ClientLogin().setVisible(true));
    }
}