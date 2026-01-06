import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.List;

public class AdminWindow extends JFrame {
    private int userId;
    private Socket socket;
    private ObjectInputStream input;
    private ObjectOutputStream output;
    private DefaultTableModel userModel;

    public AdminWindow(int userId, Socket socket, ObjectInputStream input, ObjectOutputStream output) {
        this.userId = userId;
        this.socket = socket;
        this.input = input;
        this.output = output;

        setTitle("Панель администратора (ID: " + userId + ")");
        setSize(800, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        initComponents();
        loadUsers();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnect();
            }
        });
    }

    private void initComponents() {
        userModel = new DefaultTableModel(new String[]{"ID", "Логин", "Роль"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable userTable = new JTable(userModel);
        userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton refreshBtn = new JButton("Обновить");
        JButton addBtn = new JButton("Добавить");
        JButton editBtn = new JButton("Изменить");
        JButton deleteBtn = new JButton("Удалить");
        JButton logoutBtn = new JButton("Выход");

        refreshBtn.addActionListener(e -> loadUsers());
        addBtn.addActionListener(e -> showUserDialog(null));
        editBtn.addActionListener(e -> {
            int row = userTable.getSelectedRow();
            if (row >= 0) {
                int id = (int) userModel.getValueAt(row, 0);
                String username = (String) userModel.getValueAt(row, 1);
                String role = (String) userModel.getValueAt(row, 2);
                showUserDialog(new UserData(id, username, role));
            } else {
                JOptionPane.showMessageDialog(this, "Выберите пользователя", "Предупреждение", JOptionPane.WARNING_MESSAGE);
            }
        });
        deleteBtn.addActionListener(e -> deleteUser(userTable));
        logoutBtn.addActionListener(e -> logout());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        buttonPanel.add(refreshBtn); buttonPanel.add(addBtn); buttonPanel.add(editBtn);
        buttonPanel.add(deleteBtn); buttonPanel.add(logoutBtn);

        setLayout(new BorderLayout());
        add(buttonPanel, BorderLayout.NORTH);
        add(new JScrollPane(userTable), BorderLayout.CENTER);
    }

    private void loadUsers() {
        try {
            output.writeObject(new Command("GET_USERS"));
            Object response = input.readObject();
            if (response instanceof List) {
                userModel.setRowCount(0);
                for (UserData user : (List<UserData>) response) {
                    userModel.addRow(new Object[]{user.getUserId(), user.getUsername(), user.getRole()});
                }
            }
        } catch (Exception e) {
            showError("Ошибка при загрузке: " + e.getMessage());
        }
    }

    private void showUserDialog(UserData user) {
        JDialog dialog = new JDialog(this, user == null ? "Добавить пользователя" : "Изменить пользователя", true);
        dialog.setSize(400, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField usernameField = new JTextField(20);
        JPasswordField passwordField = new JPasswordField(20);
        String[] roles = {"ADMIN", "EMPLOYEE", "STOREKEEPER"};
        JComboBox<String> roleCombo = new JComboBox<>(roles);

        if (user != null) {
            usernameField.setText(user.getUsername());
            roleCombo.setSelectedItem(user.getRole());
        }

        gbc.gridy = 0; panel.add(new JLabel("Логин:"), gbc);
        gbc.gridx = 1; panel.add(usernameField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Пароль:"), gbc);
        gbc.gridx = 1; panel.add(passwordField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(new JLabel("Роль:"), gbc);
        gbc.gridx = 1; panel.add(roleCombo, gbc);

        JButton saveBtn = new JButton("Сохранить");
        JButton cancelBtn = new JButton("Отмена");

        saveBtn.addActionListener(e -> {
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());
            String role = (String) roleCombo.getSelectedItem();

            if (username.isEmpty() || (user == null && password.isEmpty())) {
                showError("Заполните все поля");
                return;
            }

            try {
                Map<String, String> data = new HashMap<>();
                data.put("username", username);
                if (!password.isEmpty()) data.put("password", password);
                data.put("role", role);
                if (user != null) data.put("id", String.valueOf(user.getUserId()));

                Command cmd = new Command(user == null ? "ADD_USER" : "UPDATE_USER", data);
                output.writeObject(cmd);
                String result = (String) input.readObject();

                if (result.isEmpty() || result.contains("успешно")) {
                    dialog.dispose();
                    loadUsers();
                } else {
                    showError(result);
                }
            } catch (Exception ex) {
                showError("Ошибка: " + ex.getMessage());
            }
        });

        cancelBtn.addActionListener(e -> dialog.dispose());

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(saveBtn); buttonPanel.add(cancelBtn);
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2; panel.add(buttonPanel, gbc);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void deleteUser(JTable userTable) {
        int row = userTable.getSelectedRow();
        if (row < 0) {
            showError("Выберите пользователя");
            return;
        }

        int userIdToDelete = (int) userModel.getValueAt(row, 0);
        String username = (String) userModel.getValueAt(row, 1);

        if (userIdToDelete == this.userId) {
            showError("Нельзя удалить свою учетную запись");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Удалить пользователя " + username + "?",
                "Подтверждение",
                JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                Map<String, String> data = new HashMap<>();
                data.put("id", String.valueOf(userIdToDelete));
                output.writeObject(new Command("DELETE_USER", data));
                String result = (String) input.readObject();

                if (result.contains("успешно") || result.contains("удален")) {
                    loadUsers();
                } else {
                    showError(result);
                }
            } catch (Exception e) {
                showError("Ошибка: " + e.getMessage());
            }
        }
    }

    private void logout() {
        disconnect();
        dispose();
        SwingUtilities.invokeLater(() -> new ClientLogin().setVisible(true));
    }

    private void disconnect() {
        try {
            if (output != null) output.writeObject("EXIT");
            if (input != null) input.close();
            if (output != null) output.close();
            if (socket != null) socket.close();
        } catch (IOException e) { }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }
}