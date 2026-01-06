import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

public class StorekeeperWindow extends JFrame {
    private int userId;
    private Socket socket;
    private ObjectInputStream input;
    private ObjectOutputStream output;

    private DefaultTableModel deliveriesModel;
    private DefaultTableModel docsModel;
    private DefaultTableModel deliveryProductsModel;
    private DefaultTableModel productsModel;
    private DefaultTableModel assignmentsModel;

    private JTable deliveriesTable;
    private JTable assignmentsTable;

    public StorekeeperWindow(int userId, Socket socket, ObjectInputStream input, ObjectOutputStream output) {
        this.userId = userId;
        this.socket = socket;
        this.input = input;
        this.output = output;

        setTitle("Кладовщик");
        setSize(1400, 800);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        deliveriesModel = new DefaultTableModel(new String[]{"ID", "Поставщик", "Дата", "Статус"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        docsModel = new DefaultTableModel(new String[]{"Номер", "Дата"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        deliveryProductsModel = new DefaultTableModel(new String[]{"ID товара", "Товар", "Кол-во", "Ед."}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        productsModel = new DefaultTableModel(new String[]{"ID", "Наименование", "Ед.изм."}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        assignmentsModel = new DefaultTableModel(new String[]{"ID", "Товар", "Куда", "Кол-во", "Статус", "Дата"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };

        initComponents();
        loadData();

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { disconnect(); }
        });
    }

    private void initComponents() {
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("Доставки", createDeliveriesPanel());
        tabbedPane.addTab("Товары", createProductsPanel());
        tabbedPane.addTab("Задания", createAssignmentsPanel());

        JButton logoutBtn = new JButton("Выход");
        logoutBtn.addActionListener(e -> logout());

        JPanel southPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        southPanel.add(logoutBtn);

        setLayout(new BorderLayout());
        add(tabbedPane, BorderLayout.CENTER);
        add(southPanel, BorderLayout.SOUTH);
    }

    private JPanel createDeliveriesPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        deliveriesTable = new JTable(deliveriesModel);
        deliveriesTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        deliveriesTable.setRowHeight(25);

        deliveriesTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && deliveriesTable.getSelectedRow() >= 0) {
                int deliveryId = (int) deliveriesModel.getValueAt(deliveriesTable.getSelectedRow(), 0);
                loadDeliveryDetails(deliveryId);
            }
        });

        JTable docsTable = new JTable(docsModel);
        JTable productsTable = new JTable(deliveryProductsModel);

        JButton refreshBtn = new JButton("Обновить");
        JButton newDeliveryBtn = new JButton("Новая доставка");
        JButton addProductBtn = new JButton("Добавить товар");
        JButton addDocBtn = new JButton("Добавить документ");
        JButton createAssignmentBtn = new JButton("Создать задание");

        refreshBtn.addActionListener(e -> loadDeliveries());
        newDeliveryBtn.addActionListener(e -> createDelivery());
        addProductBtn.addActionListener(e -> {
            int row = deliveriesTable.getSelectedRow();
            if (row >= 0) {
                int deliveryId = (int) deliveriesModel.getValueAt(row, 0);
                addProductToDelivery(deliveryId);
            } else {
                showError("Выберите доставку");
            }
        });
        addDocBtn.addActionListener(e -> {
            int row = deliveriesTable.getSelectedRow();
            if (row >= 0) {
                int deliveryId = (int) deliveriesModel.getValueAt(row, 0);
                addDocument(deliveryId);
            } else {
                showError("Выберите доставку");
            }
        });
        createAssignmentBtn.addActionListener(e -> {
            int row = deliveriesTable.getSelectedRow();
            if (row >= 0) {
                int deliveryId = (int) deliveriesModel.getValueAt(row, 0);
                createAssignment(deliveryId);
            } else {
                showError("Выберите доставку");
            }
        });

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        buttonPanel.add(refreshBtn);
        buttonPanel.add(newDeliveryBtn);
        buttonPanel.add(addProductBtn);
        buttonPanel.add(addDocBtn);
        buttonPanel.add(createAssignmentBtn);

        JSplitPane detailsSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        JScrollPane docsScroll = new JScrollPane(docsTable);
        docsScroll.setBorder(BorderFactory.createTitledBorder("Документы"));
        JScrollPane productsScroll = new JScrollPane(productsTable);
        productsScroll.setBorder(BorderFactory.createTitledBorder("Товары"));
        detailsSplit.setLeftComponent(docsScroll);
        detailsSplit.setRightComponent(productsScroll);
        detailsSplit.setDividerLocation(300);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        JScrollPane deliveriesScroll = new JScrollPane(deliveriesTable);
        deliveriesScroll.setBorder(BorderFactory.createTitledBorder("Доставки"));
        mainSplit.setTopComponent(deliveriesScroll);
        mainSplit.setBottomComponent(detailsSplit);
        mainSplit.setDividerLocation(350);

        panel.add(buttonPanel, BorderLayout.NORTH);
        panel.add(mainSplit, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createProductsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JTable productsTable = new JTable(productsModel);
        productsTable.setRowHeight(25);

        JButton refreshBtn = new JButton("Обновить");
        JButton addBtn = new JButton("Добавить");
        JButton deleteBtn = new JButton("Удалить");

        refreshBtn.addActionListener(e -> loadProducts());
        addBtn.addActionListener(e -> addProduct());
        deleteBtn.addActionListener(e -> deleteProduct(productsTable));

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        buttonPanel.add(refreshBtn);
        buttonPanel.add(addBtn);
        buttonPanel.add(deleteBtn);

        JScrollPane scrollPane = new JScrollPane(productsTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Товары"));

        panel.add(buttonPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private JPanel createAssignmentsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        assignmentsTable = new JTable(assignmentsModel);
        assignmentsTable.setRowHeight(25);
        assignmentsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton refreshBtn = new JButton("Обновить");
        JButton viewBtn = new JButton("Просмотреть");

        refreshBtn.addActionListener(e -> loadAssignments());
        viewBtn.addActionListener(e -> viewAssignmentDetails());

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        buttonPanel.add(refreshBtn);
        buttonPanel.add(viewBtn);

        JScrollPane scrollPane = new JScrollPane(assignmentsTable);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Задания"));

        panel.add(buttonPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        return panel;
    }

    private void loadData() {
        loadDeliveries();
        loadProducts();
        loadAssignments();
    }

    private void loadDeliveries() {
        try {
            output.writeObject(new Command("GET_DELIVERIES"));
            Object response = input.readObject();
            if (response instanceof List) {
                deliveriesModel.setRowCount(0);
                for (DeliveryData delivery : (List<DeliveryData>) response) {
                    deliveriesModel.addRow(new Object[]{
                            delivery.getDeliveryId(),
                            delivery.getSupplierName(),
                            delivery.getDeliveryDate(),
                            delivery.getStatus()
                    });
                }
            }
        } catch (Exception e) {
            showError("Ошибка загрузки: " + e.getMessage());
        }
    }

    private void loadProducts() {
        try {
            output.writeObject(new Command("GET_PRODUCTS"));
            Object response = input.readObject();
            if (response instanceof List) {
                productsModel.setRowCount(0);
                for (ProductData product : (List<ProductData>) response) {
                    productsModel.addRow(new Object[]{
                            product.getProductId(),
                            product.getName(),
                            product.getUnit()
                    });
                }
            }
        } catch (Exception e) {
            showError("Ошибка загрузки: " + e.getMessage());
        }
    }

    private void loadAssignments() {
        try {
            output.writeObject(new Command("GET_ASSIGNMENTS"));
            Object response = input.readObject();
            if (response instanceof List) {
                assignmentsModel.setRowCount(0);
                SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm");
                for (AssignmentData assignment : (List<AssignmentData>) response) {
                    assignmentsModel.addRow(new Object[]{
                            assignment.getAssignmentId(),
                            assignment.getProductName(),
                            assignment.getToLocation(),
                            assignment.getQuantity(),
                            assignment.getStatus(),
                            sdf.format(assignment.getAssignedDate())
                    });
                }
            }
        } catch (Exception e) {
            showError("Ошибка загрузки: " + e.getMessage());
        }
    }

    private void loadDeliveryDetails(int deliveryId) {
        try {
            Map<String, String> data = new HashMap<>();
            data.put("delivery_id", String.valueOf(deliveryId));
            output.writeObject(new Command("GET_DELIVERY_DOCUMENTS", data));
            Object docsResponse = input.readObject();
            if (docsResponse instanceof List) {
                docsModel.setRowCount(0);
                for (DocumentData doc : (List<DocumentData>) docsResponse) {
                    docsModel.addRow(new Object[]{doc.getDocNumber(), doc.getDocDate()});
                }
            }

            output.writeObject(new Command("GET_DELIVERY_PRODUCTS", data));
            Object productsResponse = input.readObject();
            if (productsResponse instanceof List) {
                deliveryProductsModel.setRowCount(0);
                for (DeliveryProductData product : (List<DeliveryProductData>) productsResponse) {
                    deliveryProductsModel.addRow(new Object[]{
                            product.getProductId(),
                            product.getProductName(),
                            product.getQuantity(),
                            product.getUnit()
                    });
                }
            }
        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void createDelivery() {
        try {
            output.writeObject(new Command("GET_SUPPLIERS"));
            Object response = input.readObject();
            if (!(response instanceof List)) {
                showError("Ошибка получения поставщиков");
                return;
            }

            List<SupplierData> suppliers = (List<SupplierData>) response;
            if (suppliers.isEmpty()) {
                showError("Нет поставщиков");
                return;
            }

            JDialog dialog = new JDialog(this, "Новая доставка", true);
            dialog.setSize(400, 200);
            dialog.setLocationRelativeTo(this);

            JPanel panel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 5, 5, 5);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            JComboBox<String> supplierCombo = new JComboBox<>();
            for (SupplierData s : suppliers) {
                supplierCombo.addItem(s.getName() + " (ID: " + s.getSupplierId() + ")");
            }

            JTextField dateField = new JTextField(new SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date()), 10);

            gbc.gridy = 0; panel.add(new JLabel("Поставщик:"), gbc);
            gbc.gridx = 1; panel.add(supplierCombo, gbc);
            gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Дата:"), gbc);
            gbc.gridx = 1; panel.add(dateField, gbc);

            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
            JButton saveButton = new JButton("Создать");
            JButton cancelButton = new JButton("Отмена");

            saveButton.addActionListener(e -> {
                if (supplierCombo.getSelectedIndex() == -1) {
                    showError("Выберите поставщика");
                    return;
                }

                String dateStr = dateField.getText().trim();
                if (dateStr.isEmpty()) {
                    showError("Введите дату");
                    return;
                }

                try {
                    String selected = (String) supplierCombo.getSelectedItem();
                    int supplierId = Integer.parseInt(selected.substring(selected.lastIndexOf("ID: ") + 4, selected.length() - 1));

                    Map<String, String> deliveryData = new HashMap<>();
                    deliveryData.put("supplier_id", String.valueOf(supplierId));
                    deliveryData.put("delivery_date", dateStr);

                    output.writeObject(new Command("CREATE_DELIVERY", deliveryData));
                    String result = (String) input.readObject();

                    if (result.matches("\\d+") || result.isEmpty()) {
                        dialog.dispose();
                        loadDeliveries();
                    } else {
                        showError(result);
                    }
                } catch (Exception ex) {
                    showError("Ошибка: " + ex.getMessage());
                }
            });

            cancelButton.addActionListener(e -> dialog.dispose());

            buttonPanel.add(saveButton);
            buttonPanel.add(cancelButton);

            gbc.gridx = 0;
            gbc.gridy = 2;
            gbc.gridwidth = 2;
            panel.add(buttonPanel, gbc);

            dialog.add(panel);
            dialog.setVisible(true);

        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void addProductToDelivery(int deliveryId) {
        try {
            output.writeObject(new Command("GET_PRODUCTS"));
            Object response = input.readObject();
            if (!(response instanceof List)) {
                showError("Ошибка получения товаров");
                return;
            }

            List<ProductData> allProducts = (List<ProductData>) response;
            if (allProducts.isEmpty()) {
                showError("Нет товаров");
                return;
            }

            JDialog dialog = new JDialog(this, "Добавить товар", true);
            dialog.setSize(400, 200);
            dialog.setLocationRelativeTo(this);

            JPanel panel = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 5, 5, 5);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            JComboBox<String> productCombo = new JComboBox<>();
            for (ProductData p : allProducts) {
                productCombo.addItem(p.getName() + " [" + p.getUnit() + "]");
            }

            JTextField quantityField = new JTextField("1", 5);

            gbc.gridy = 0; panel.add(new JLabel("Товар:"), gbc);
            gbc.gridx = 1; panel.add(productCombo, gbc);
            gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Количество:"), gbc);
            gbc.gridx = 1; panel.add(quantityField, gbc);

            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
            JButton saveButton = new JButton("Добавить");
            JButton cancelButton = new JButton("Отмена");

            saveButton.addActionListener(e -> {
                if (productCombo.getSelectedIndex() == -1) {
                    showError("Выберите товар");
                    return;
                }

                String quantityStr = quantityField.getText().trim();
                if (!quantityStr.matches("\\d+")) {
                    showError("Введите число");
                    return;
                }

                try {
                    int selectedIndex = productCombo.getSelectedIndex();
                    ProductData selectedProduct = allProducts.get(selectedIndex);
                    int productId = selectedProduct.getProductId();

                    Map<String, String> data = new HashMap<>();
                    data.put("delivery_id", String.valueOf(deliveryId));
                    data.put("product_id", String.valueOf(productId));
                    data.put("quantity", quantityStr);

                    output.writeObject(new Command("ADD_PRODUCT_TO_DELIVERY", data));
                    String result = (String) input.readObject();

                    if (!result.isEmpty()) {
                        showError(result);
                    } else {
                        dialog.dispose();
                        loadDeliveryDetails(deliveryId);
                    }
                } catch (Exception ex) {
                    showError("Ошибка: " + ex.getMessage());
                }
            });

            cancelButton.addActionListener(e -> dialog.dispose());

            buttonPanel.add(saveButton);
            buttonPanel.add(cancelButton);

            gbc.gridx = 0;
            gbc.gridy = 2;
            gbc.gridwidth = 2;
            panel.add(buttonPanel, gbc);

            dialog.add(panel);
            dialog.setVisible(true);

        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void addDocument(int deliveryId) {
        JDialog dialog = new JDialog(this, "Добавить документ", true);
        dialog.setSize(400, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField numberField = new JTextField(20);
        JTextField dateField = new JTextField(new SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date()), 10);

        gbc.gridy = 0; panel.add(new JLabel("Номер:"), gbc);
        gbc.gridx = 1; panel.add(numberField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Дата:"), gbc);
        gbc.gridx = 1; panel.add(dateField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton saveButton = new JButton("Добавить");
        JButton cancelButton = new JButton("Отмена");

        saveButton.addActionListener(e -> {
            String number = numberField.getText().trim();
            String date = dateField.getText().trim();

            if (number.isEmpty() || date.isEmpty()) {
                showError("Заполните поля");
                return;
            }

            try {
                Map<String, String> data = new HashMap<>();
                data.put("delivery_id", String.valueOf(deliveryId));
                data.put("doc_number", number);
                data.put("doc_date", date);

                output.writeObject(new Command("ADD_DOCUMENT", data));
                String result = (String) input.readObject();

                if (!result.isEmpty()) {
                    showError(result);
                } else {
                    dialog.dispose();
                    loadDeliveryDetails(deliveryId);
                }
            } catch (Exception ex) {
                showError("Ошибка: " + ex.getMessage());
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        panel.add(buttonPanel, gbc);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void createAssignment(int deliveryId) {
        try {
            Map<String, String> data = new HashMap<>();
            data.put("delivery_id", String.valueOf(deliveryId));
            output.writeObject(new Command("GET_AVAILABLE_PRODUCTS", data));
            Object response = input.readObject();

            if (!(response instanceof List)) {
                showError("Ошибка получения товаров");
                return;
            }

            List<DeliveryProductData> availableProducts = (List<DeliveryProductData>) response;
            if (availableProducts.isEmpty()) {
                showError("Нет доступных товаров в этой доставке");
                return;
            }

            JDialog dialog = new JDialog(this, "Создать задание", true);
            dialog.setSize(400, 200);
            dialog.setLocationRelativeTo(this);

            JPanel panel = new JPanel(new GridBagLayout());
            panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(5, 5, 5, 5);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            JComboBox<String> productCombo = new JComboBox<>();
            for (DeliveryProductData product : availableProducts) {
                productCombo.addItem(product.getProductName() + " (доступно: " + product.getQuantity() + " шт.)");
            }

            JTextField quantityField = new JTextField("1", 5);
            JTextField toField = new JTextField(15);
            toField.setText("Секция А,Стеллаж 1");

            gbc.gridx = 0;
            gbc.gridy = 0;
            panel.add(new JLabel("Товар:"), gbc);
            gbc.gridx = 1;
            panel.add(productCombo, gbc);
            gbc.gridx = 0;
            gbc.gridy = 1;
            panel.add(new JLabel("Количество (шт.):"), gbc);
            gbc.gridx = 1;
            panel.add(quantityField, gbc);
            gbc.gridx = 0;
            gbc.gridy = 2;
            panel.add(new JLabel("Место назначения:"), gbc);
            gbc.gridx = 1;
            panel.add(toField, gbc);

            JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
            JButton saveButton = new JButton("Создать");
            JButton cancelButton = new JButton("Отмена");

            saveButton.addActionListener(e -> {
                try {
                    int selectedIndex = productCombo.getSelectedIndex();
                    if (selectedIndex == -1) {
                        showError("Выберите товар");
                        return;
                    }

                    DeliveryProductData selectedProduct = availableProducts.get(selectedIndex);
                    int productId = selectedProduct.getProductId();
                    int availableQuantity = selectedProduct.getQuantity();

                    String quantityStr = quantityField.getText().trim();
                    if (!quantityStr.matches("\\d+")) {
                        showError("Введите целое число для количества");
                        return;
                    }

                    int requestedQuantity = Integer.parseInt(quantityStr);
                    if (requestedQuantity <= 0) {
                        showError("Количество должно быть больше 0");
                        return;
                    }

                    if (requestedQuantity > availableQuantity) {
                        showError("Доступно только " + availableQuantity + " шт.");
                        return;
                    }

                    String toLocation = toField.getText().trim();
                    if (toLocation.isEmpty()) {
                        showError("Введите место назначения");
                        return;
                    }

                    Map<String, String> assignmentData = new HashMap<>();
                    assignmentData.put("delivery_id", String.valueOf(deliveryId));
                    assignmentData.put("product_id", String.valueOf(productId));
                    assignmentData.put("quantity", quantityStr);
                    assignmentData.put("to_location", toLocation);
                    assignmentData.put("assigned_by", String.valueOf(userId));

                    output.writeObject(new Command("CREATE_ASSIGNMENT", assignmentData));
                    String result = (String) input.readObject();

                    if (result.matches("\\d+")) {
                        dialog.dispose();
                        loadAssignments();
                        loadDeliveryDetails(deliveryId);
                        loadDeliveries(); // Обновляем список доставок для отображения нового статуса
                        showMessage("Задание создано. ID: " + result);
                    } else if (result.contains("Ошибка") || result.contains("Недостаточно")) {
                        showError(result);
                    } else if (!result.isEmpty()) {
                        showError(result);
                    } else {
                        dialog.dispose();
                        loadAssignments();
                        loadDeliveryDetails(deliveryId);
                        loadDeliveries(); // Обновляем список доставок
                        showMessage("Задание успешно создано");
                    }
                } catch (Exception ex) {
                    showError("Ошибка: " + ex.getMessage());
                }
            });

            cancelButton.addActionListener(e -> dialog.dispose());

            buttonPanel.add(saveButton);
            buttonPanel.add(cancelButton);

            gbc.gridx = 0;
            gbc.gridy = 3;
            gbc.gridwidth = 2;
            gbc.fill = GridBagConstraints.CENTER;
            panel.add(buttonPanel, gbc);

            dialog.add(panel);
            dialog.setVisible(true);

        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void viewAssignmentDetails() {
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
                        "Поставщик: " + assignment.getSupplierName() + "\n" +
                        "Товар: " + assignment.getProductName() + "\n" +
                        "Количество: " + assignment.getQuantity() + "\n" +
                        "Откуда: " + assignment.getFromLocation() + "\n" +
                        "Куда: " + assignment.getToLocation() + "\n" +
                        "Создал: " + assignment.getAssignedByName() + "\n" +
                        "Дата: " + sdf.format(assignment.getAssignedDate()) + "\n" +
                        "Статус: " + assignment.getStatus();

                JOptionPane.showMessageDialog(this, message, "Детали задания", JOptionPane.INFORMATION_MESSAGE);
            } else {
                showError("Не удалось получить детали");
            }
        } catch (Exception e) {
            showError("Ошибка: " + e.getMessage());
        }
    }

    private void addProduct() {
        JDialog dialog = new JDialog(this, "Новый товар", true);
        dialog.setSize(400, 200);
        dialog.setLocationRelativeTo(this);

        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField nameField = new JTextField(20);
        JTextField unitField = new JTextField("шт.", 10);

        gbc.gridy = 0; panel.add(new JLabel("Наименование:"), gbc);
        gbc.gridx = 1; panel.add(nameField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Единица:"), gbc);
        gbc.gridx = 1; panel.add(unitField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton saveButton = new JButton("Добавить");
        JButton cancelButton = new JButton("Отмена");

        saveButton.addActionListener(e -> {
            String name = nameField.getText().trim();
            String unit = unitField.getText().trim();

            if (name.isEmpty() || unit.isEmpty()) {
                showError("Заполните поля");
                return;
            }

            try {
                Map<String, String> data = new HashMap<>();
                data.put("name", name);
                data.put("unit", unit);

                output.writeObject(new Command("ADD_PRODUCT", data));
                String result = (String) input.readObject();

                if (!result.isEmpty()) {
                    showError(result);
                } else {
                    dialog.dispose();
                    loadProducts();
                }
            } catch (Exception ex) {
                showError("Ошибка: " + ex.getMessage());
            }
        });

        cancelButton.addActionListener(e -> dialog.dispose());

        buttonPanel.add(saveButton);
        buttonPanel.add(cancelButton);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        panel.add(buttonPanel, gbc);

        dialog.add(panel);
        dialog.setVisible(true);
    }

    private void deleteProduct(JTable productsTable) {
        int row = productsTable.getSelectedRow();
        if (row < 0) {
            showError("Выберите товар");
            return;
        }

        int productId = (int) productsModel.getValueAt(row, 0);
        String productName = (String) productsModel.getValueAt(row, 1);

        int confirm = JOptionPane.showConfirmDialog(this,
                "Удалить товар?\n" + productName,
                "Подтверждение",
                JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                Map<String, String> data = new HashMap<>();
                data.put("id", String.valueOf(productId));
                output.writeObject(new Command("DELETE_PRODUCT", data));
                String result = (String) input.readObject();

                if (result.contains("удален") || result.contains("успешно") || result.isEmpty()) {
                    showMessage("Товар успешно удален");
                    loadProducts();
                } else {
                    showError("Ошибка при удалении: " + result);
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