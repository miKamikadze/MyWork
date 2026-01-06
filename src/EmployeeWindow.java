import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

public class EmployeeWindow extends JFrame {
    private int userId;
    private Socket socket;
    private ObjectInputStream input;
    private ObjectOutputStream output;
    private DefaultTableModel assignmentsModel;

    public EmployeeWindow(int userId, Socket socket, ObjectInputStream input, ObjectOutputStream output) {
        this.userId = userId;
        this.socket = socket;
        this.input = input;
        this.output = output;

        setTitle("Работник склада");
        setSize(1200, 600);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        assignmentsModel = new DefaultTableModel(new String[]{"ID", "Товар", "Откуда", "Куда", "Кол-во", "Статус", "Дата"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        initComponents();
        loadAssignments();

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { disconnect(); }
        });
    }

    private void initComponents() {
        JTable assignmentsTable = new JTable(assignmentsModel);
        assignmentsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        assignmentsTable.setRowHeight(25);

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        filterPanel.setBorder(BorderFactory.createTitledBorder("Фильтр"));

        JComboBox<String> statusFilter = new JComboBox<>(new String[]{"Все", "ожидает выполнения", "выполнено"});
        JButton applyFilterBtn = new JButton("Применить");
        JButton clearFilterBtn = new JButton("Сбросить");
        JButton refreshBtn = new JButton("Обновить");

        filterPanel.add(new JLabel("Статус:"));
        filterPanel.add(statusFilter);
        filterPanel.add(applyFilterBtn);
        filterPanel.add(clearFilterBtn);
        filterPanel.add(refreshBtn);

        applyFilterBtn.addActionListener(e -> filterByStatus((String) statusFilter.getSelectedItem()));
        clearFilterBtn.addActionListener(e -> {
            statusFilter.setSelectedIndex(0);
            loadAssignments();
        });
        refreshBtn.addActionListener(e -> loadAssignments());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        JButton completeBtn = new JButton("Завершить задание");
        JButton viewBtn = new JButton("Просмотреть");
        JButton logoutBtn = new JButton("Выход");

        completeBtn.addActionListener(e -> completeAssignment(assignmentsTable));
        viewBtn.addActionListener(e -> viewAssignmentDetails(assignmentsTable));
        logoutBtn.addActionListener(e -> logout());

        buttonPanel.add(completeBtn);
        buttonPanel.add(viewBtn);
        buttonPanel.add(logoutBtn);

        JScrollPane scrollPane = new JScrollPane(assignmentsTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Задания"));

        setLayout(new BorderLayout(5, 5));
        add(filterPanel, BorderLayout.NORTH);
        add(buttonPanel, BorderLayout.SOUTH);
        add(scrollPane, BorderLayout.CENTER);
    }

    private void loadAssignments() {
        try {
            output.writeObject(new Command("GET_ASSIGNMENTS"));
            Object response = input.readObject();
            if (response instanceof List) {
                updateAssignmentsTable((List<AssignmentData>) response, "Все");
            }
        } catch (Exception e) {
            showError("Ошибка загрузки: " + e.getMessage());
        }
    }

    private void filterByStatus(String statusFilter) {
        try {
            output.writeObject(new Command("GET_ASSIGNMENTS"));
            Object response = input.readObject();
            if (response instanceof List) {
                updateAssignmentsTable((List<AssignmentData>) response, statusFilter);
            }
        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void updateAssignmentsTable(List<AssignmentData> assignments, String statusFilter) {
        assignmentsModel.setRowCount(0);
        SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
        for (AssignmentData assignment : assignments) {
            if (statusFilter.equals("Все") || assignment.getStatus().equals(statusFilter)) {
                assignmentsModel.addRow(new Object[]{
                        assignment.getAssignmentId(),
                        assignment.getProductName(),
                        assignment.getFromLocation(),
                        assignment.getToLocation(),
                        assignment.getQuantity(),
                        assignment.getStatus(),
                        sdf.format(assignment.getAssignedDate())
                });
            }
        }
    }

    private void completeAssignment(JTable assignmentsTable) {
        int row = assignmentsTable.getSelectedRow();
        if (row < 0) {
            showError("Выберите задание");
            return;
        }

        int assignmentId = (int) assignmentsModel.getValueAt(row, 0);
        String currentStatus = (String) assignmentsModel.getValueAt(row, 5);

        if ("выполнено".equals(currentStatus)) {
            showError("Задание уже выполнено");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this, "Выполнить это задание?", "Подтверждение", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            Map<String, String> data = new HashMap<>();
            data.put("assignment_id", String.valueOf(assignmentId));
            data.put("user_id", String.valueOf(userId));

            output.writeObject(new Command("COMPLETE_ASSIGNMENT", data));
            String result = (String) input.readObject();

            if (result.contains("выполнено") || result.contains("успешно")) {
                assignmentsModel.setValueAt("выполнено", row, 5);
                showMessage("Задание выполнено");
                loadAssignments();
            } else {
                showError(result);
            }
        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void viewAssignmentDetails(JTable assignmentsTable) {
        int row = assignmentsTable.getSelectedRow();
        if (row < 0) {
            showError("Выберите задание");
            return;
        }

        int assignmentId = (int) assignmentsModel.getValueAt(row, 0);

        try {
            Map<String, String> data = new HashMap<>();
            data.put("assignment_id", String.valueOf(assignmentId));
            output.writeObject(new Command("GET_ASSIGNMENT_DETAILS", data));
            Object response = input.readObject();

            if (response instanceof AssignmentData) {
                AssignmentData assignment = (AssignmentData) response;
                SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");

                String message = "ID задания: " + assignment.getAssignmentId() + "\n" +
                        "Товар: " + assignment.getProductName() + "\n" +
                        "Количество: " + assignment.getQuantity() + "\n" +
                        "Откуда: " + assignment.getFromLocation() + "\n" +
                        "Куда: " + assignment.getToLocation() + "\n" +
                        "Статус: " + assignment.getStatus() + "\n" +
                        "Дата: " + sdf.format(assignment.getAssignedDate());

                JTextArea textArea = new JTextArea(message);
                textArea.setEditable(false);

                JScrollPane scrollPane = new JScrollPane(textArea);
                scrollPane.setPreferredSize(new Dimension(400, 200));

                JOptionPane.showMessageDialog(this, scrollPane, "Детали задания", JOptionPane.INFORMATION_MESSAGE);
            } else {
                showError("Не удалось получить детали");
            }
        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void logout() {
        disconnect();
        dispose();
        SwingUtilities.invokeLater(() -> new ClientLogin().setVisible(true));
    }

    private void disconnect() {
        try {
            if (output != null) {
                output.writeObject("EXIT");
                output.flush();
            }
            if (input != null) input.close();
            if (output != null) output.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Ошибка", JOptionPane.ERROR_MESSAGE);
    }

    private void showMessage(String message) {
        JOptionPane.showMessageDialog(this, message, "Информация", JOptionPane.INFORMATION_MESSAGE);
    }
}