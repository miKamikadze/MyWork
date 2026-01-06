import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CommandProcessor {
    private Connection dbConnection;

    public CommandProcessor(Connection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public AuthResponse authenticate(AuthRequest request) {
        try {
            String sql = "SELECT user_id, username, role FROM user WHERE username = ? AND password = ?";
            PreparedStatement stmt = dbConnection.prepareStatement(sql);
            stmt.setString(1, request.getUsername());
            stmt.setString(2, request.getPassword());
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                String role = rs.getString("role");
                int userId = rs.getInt("user_id");
                stmt.close();
                return new AuthResponse(true, "Аутентификация успешна", role, userId);
            } else {
                stmt.close();
                return new AuthResponse(false, "Неверные учетные данные", null, 0);
            }
        } catch (SQLException e) {
            return new AuthResponse(false, "Ошибка БД: " + e.getMessage(), null, 0);
        }
    }

    public Object processCommand(Command command) {
        try {
            switch (command.getType()) {
                case "GET_USERS": return getUsers();
                case "ADD_USER": return addUser(command.getData());
                case "UPDATE_USER": return updateUser(command.getData());
                case "DELETE_USER": return deleteUser(command.getData());
                case "GET_AVAILABLE_PRODUCTS": return getAvailableProducts(Integer.parseInt(command.getData().get("delivery_id")));
                case "GET_DELIVERIES": return getDeliveries();
                case "GET_DELIVERY_DOCUMENTS": return getDocuments(Integer.parseInt(command.getData().get("delivery_id")));
                case "GET_DELIVERY_PRODUCTS": return getDeliveryProducts(Integer.parseInt(command.getData().get("delivery_id")));
                case "ADD_DOCUMENT": return addDocument(command.getData());
                case "CREATE_DELIVERY": return createDelivery(command.getData());
                case "ADD_PRODUCT_TO_DELIVERY": return addProductToDelivery(command.getData());
                case "UPDATE_DELIVERY_STATUS": return updateDeliveryStatus(command.getData());
                case "GET_PRODUCTS": return getProducts();
                case "ADD_PRODUCT": return addProduct(command.getData());
                case "DELETE_PRODUCT": return deleteProduct(command.getData());
                case "GET_SUPPLIERS": return getSuppliers();
                case "GET_ASSIGNMENTS": return getAssignments();
                case "GET_ASSIGNMENTS_BY_DELIVERY": return getAssignmentsByDelivery(Integer.parseInt(command.getData().get("delivery_id")));
                case "CREATE_ASSIGNMENT": return createAssignment(command.getData());
                case "GET_ASSIGNMENT_DETAILS": return getAssignmentDetails(Integer.parseInt(command.getData().get("assignment_id")));
                case "GET_MOVEMENTS": return getMovements();
                case "GET_MOVEMENTS_BY_USER": return getMovementsByUser(Integer.parseInt(command.getData().get("user_id")));
                case "CREATE_MOVEMENT": return createMovement(command.getData());
                case "COMPLETE_ASSIGNMENT": return completeAssignment(command.getData());
                case "UPDATE_MOVEMENT_STATUS": return updateMovementStatus(command.getData());
                case "GET_STATISTICS": return getStatistics();
                default: return "Неизвестная команда";
            }
        } catch (SQLException e) {
            return "Ошибка БД: " + e.getMessage();
        } catch (NumberFormatException e) {
            return "Ошибка формата данных";
        } catch (Exception e) {
            return "Ошибка: " + e.getMessage();
        }
    }

    private List<UserData> getUsers() throws SQLException {
        List<UserData> users = new ArrayList<>();
        String sql = "SELECT user_id, username, role FROM user ORDER BY username";
        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                UserData user = new UserData();
                user.setUserId(rs.getInt("user_id"));
                user.setUsername(rs.getString("username"));
                user.setRole(rs.getString("role"));
                users.add(user);
            }
        }
        return users;
    }

    private String addUser(Map<String, String> data) throws SQLException {
        String sql = "INSERT INTO user (username, password, role) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setString(1, data.get("username"));
            stmt.setString(2, data.get("password"));
            stmt.setString(3, data.get("role"));
            stmt.executeUpdate();
            return "";
        } catch (SQLException e) {
            return "Ошибка: " + e.getMessage();
        }
    }

    private String updateUser(Map<String, String> data) throws SQLException {
        String password = data.get("password");

        if (password != null && !password.isEmpty()) {
            String sql = "UPDATE user SET username = ?, password = ?, role = ? WHERE user_id = ?";
            try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
                stmt.setString(1, data.get("username"));
                stmt.setString(2, password);
                stmt.setString(3, data.get("role"));
                stmt.setInt(4, Integer.parseInt(data.get("id")));
                return stmt.executeUpdate() > 0 ? "" : "Пользователь не найден";
            }
        } else {
            String sql = "UPDATE user SET username = ?, role = ? WHERE user_id = ?";
            try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
                stmt.setString(1, data.get("username"));
                stmt.setString(2, data.get("role"));
                stmt.setInt(3, Integer.parseInt(data.get("id")));
                return stmt.executeUpdate() > 0 ? "" : "Пользователь не найден";
            }
        }
    }

    private String deleteUser(Map<String, String> data) throws SQLException {
        String sql = "DELETE FROM user WHERE user_id = ?";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(data.get("id")));
            return stmt.executeUpdate() > 0 ? "Пользователь удален" : "Пользователь не найден";
        }
    }

    private List<DeliveryData> getDeliveries() throws SQLException {
        List<DeliveryData> deliveries = new ArrayList<>();
        String sql = "SELECT d.*, s.name as supplier_name FROM delivery d " +
                "LEFT JOIN supplier s ON d.supplier_id = s.supplier_id " +
                "ORDER BY d.delivery_date DESC";
        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                DeliveryData delivery = new DeliveryData();
                delivery.setDeliveryId(rs.getInt("delivery_id"));
                delivery.setSupplierId(rs.getInt("supplier_id"));
                delivery.setDeliveryDate(rs.getDate("delivery_date"));
                delivery.setStatus(rs.getString("status"));
                delivery.setSupplierName(rs.getString("supplier_name"));
                deliveries.add(delivery);
            }
        }
        return deliveries;
    }

    private List<DocumentData> getDocuments(int deliveryId) throws SQLException {
        List<DocumentData> documents = new ArrayList<>();
        String sql = "SELECT * FROM documents WHERE delivery_id = ? ORDER BY doc_date DESC";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, deliveryId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    DocumentData document = new DocumentData();
                    document.setDocumentId(rs.getInt("document_id"));
                    document.setDeliveryId(rs.getInt("delivery_id"));
                    document.setDocNumber(rs.getString("doc_number"));
                    document.setDocDate(rs.getDate("doc_date"));
                    documents.add(document);
                }
            }
        }
        return documents;
    }

    private String addDocument(Map<String, String> data) throws SQLException {
        String sql = "INSERT INTO documents (delivery_id, doc_number, doc_date) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(data.get("delivery_id")));
            stmt.setString(2, data.get("doc_number"));
            stmt.setDate(3, Date.valueOf(data.get("doc_date")));
            stmt.executeUpdate();
            return "";
        } catch (SQLException e) {
            return "Ошибка: " + e.getMessage();
        }
    }

    private List<DeliveryProductData> getDeliveryProducts(int deliveryId) throws SQLException {
        List<DeliveryProductData> products = new ArrayList<>();
        String sql = "SELECT dp.*, p.name as product_name, p.unit FROM delivery_products dp JOIN product p ON dp.product_id = p.product_id WHERE dp.delivery_id = ?";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, deliveryId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    DeliveryProductData product = new DeliveryProductData();
                    product.setDeliveryId(rs.getInt("delivery_id"));
                    product.setProductId(rs.getInt("product_id"));
                    product.setQuantity(rs.getInt("quantity"));
                    product.setProductName(rs.getString("product_name"));
                    product.setUnit(rs.getString("unit"));
                    products.add(product);
                }
            }
        }
        return products;
    }

    private String createDelivery(Map<String, String> data) throws SQLException {
        String sql = "INSERT INTO delivery (supplier_id, delivery_date, status) VALUES (?, ?, 'ожидает')";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, Integer.parseInt(data.get("supplier_id")));
            stmt.setDate(2, Date.valueOf(data.get("delivery_date")));
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    int newId = keys.getInt(1);
                    String docSql = "INSERT INTO documents (delivery_id, doc_number, doc_date) VALUES (?, ?, ?)";
                    try (PreparedStatement docStmt = dbConnection.prepareStatement(docSql)) {
                        docStmt.setInt(1, newId);
                        docStmt.setString(2, "НКЛ-" + newId);
                        docStmt.setDate(3, Date.valueOf(data.get("delivery_date")));
                        docStmt.executeUpdate();
                    }
                    return String.valueOf(newId);
                }
            }
            return "";
        } catch (SQLException e) {
            return "Ошибка: " + e.getMessage();
        }
    }

    private String addProductToDelivery(Map<String, String> data) throws SQLException {
        String sql = "INSERT INTO delivery_products (delivery_id, product_id, quantity) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(data.get("delivery_id")));
            stmt.setInt(2, Integer.parseInt(data.get("product_id")));
            stmt.setInt(3, Integer.parseInt(data.get("quantity")));
            stmt.executeUpdate();
            return "";
        } catch (SQLException e) {
            return "Ошибка: " + e.getMessage();
        }
    }


    private String updateDeliveryStatus(Map<String, String> data) throws SQLException {
        String sql = "UPDATE delivery SET status = ? WHERE delivery_id = ?";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            String status = data.get("status");

            if (!status.equals("ожидает") &&
                    !status.equals("в обработке") &&
                    !status.equals("обработана") &&
                    !status.equals("отменена")) {
                return "Недопустимый статус. Разрешены: ожидает, в обработке, обработана, отменена";
            }

            stmt.setString(1, status);
            stmt.setInt(2, Integer.parseInt(data.get("delivery_id")));
            return stmt.executeUpdate() > 0 ? "Статус обновлен" : "Ошибка";
        }
    }


    private List<ProductData> getProducts() throws SQLException {
        List<ProductData> products = new ArrayList<>();
        String sql = "SELECT * FROM product ORDER BY name";
        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                ProductData product = new ProductData();
                product.setProductId(rs.getInt("product_id"));
                product.setName(rs.getString("name"));
                product.setUnit(rs.getString("unit"));
                products.add(product);
            }
        }
        return products;
    }

    private String addProduct(Map<String, String> data) throws SQLException {
        String sql = "INSERT INTO product (name, unit) VALUES (?, ?)";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setString(1, data.get("name"));
            stmt.setString(2, data.get("unit"));
            stmt.executeUpdate();
            return "";
        } catch (SQLException e) {
            return "Ошибка: " + e.getMessage();
        }
    }

    private String deleteProduct(Map<String, String> data) throws SQLException {
        String sql = "DELETE FROM product WHERE product_id = ?";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(data.get("id")));
            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected > 0) {
                return "Товар удален";
            } else {
                return "Товар не найден";
            }
        } catch (SQLException e) {
            if (e.getMessage().contains("foreign key constraint")) {
                return "Нельзя удалить товар: используется в доставках";
            }
            return "Ошибка удаления: " + e.getMessage();
        }
    }

    private List<SupplierData> getSuppliers() throws SQLException {
        List<SupplierData> suppliers = new ArrayList<>();
        String sql = "SELECT * FROM supplier ORDER BY name";
        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                SupplierData supplier = new SupplierData();
                supplier.setSupplierId(rs.getInt("supplier_id"));
                supplier.setName(rs.getString("name"));
                supplier.setContactInfo(rs.getString("contact_info"));
                suppliers.add(supplier);
            }
        }
        return suppliers;
    }

    private List<AssignmentData> getAssignments() throws SQLException {
        List<AssignmentData> assignments = new ArrayList<>();
        String sql = "SELECT a.*, p.name as product_name, u.username as assigned_by_name, s.name as supplier_name FROM delivery_assignments a JOIN product p ON a.product_id = p.product_id JOIN user u ON a.assigned_by = u.user_id JOIN delivery d ON a.delivery_id = d.delivery_id LEFT JOIN supplier s ON d.supplier_id = s.supplier_id ORDER BY a.assigned_date DESC";
        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                assignments.add(createAssignmentFromResultSet(rs));
            }
        }
        return assignments;
    }

    private List<AssignmentData> getAssignmentsByDelivery(int deliveryId) throws SQLException {
        List<AssignmentData> assignments = new ArrayList<>();
        String sql = "SELECT a.*, p.name as product_name, u.username as assigned_by_name FROM delivery_assignments a JOIN product p ON a.product_id = p.product_id JOIN user u ON a.assigned_by = u.user_id WHERE a.delivery_id = ? ORDER BY a.assigned_date DESC";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, deliveryId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    AssignmentData assignment = createAssignmentFromResultSet(rs);
                    assignments.add(assignment);
                }
            }
        }
        return assignments;
    }

    private AssignmentData getAssignmentDetails(int assignmentId) throws SQLException {
        String sql = "SELECT a.*, p.name as product_name, u.username as assigned_by_name, s.name as supplier_name, d.delivery_date FROM delivery_assignments a JOIN product p ON a.product_id = p.product_id JOIN user u ON a.assigned_by = u.user_id JOIN delivery d ON a.delivery_id = d.delivery_id LEFT JOIN supplier s ON d.supplier_id = s.supplier_id WHERE a.assignment_id = ?";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, assignmentId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return createAssignmentFromResultSet(rs);
                }
            }
        }
        return null;
    }

    private AssignmentData createAssignmentFromResultSet(ResultSet rs) throws SQLException {
        AssignmentData assignment = new AssignmentData();
        assignment.setAssignmentId(rs.getInt("assignment_id"));
        assignment.setDeliveryId(rs.getInt("delivery_id"));
        assignment.setProductId(rs.getInt("product_id"));
        assignment.setQuantity(rs.getInt("quantity"));
        assignment.setFromLocation(rs.getString("from_location"));
        assignment.setToLocation(rs.getString("to_location"));
        assignment.setAssignedBy(rs.getInt("assigned_by"));
        assignment.setAssignedDate(rs.getTimestamp("assigned_date"));
        assignment.setStatus(rs.getString("status"));
        assignment.setProductName(rs.getString("product_name"));
        assignment.setAssignedByName(rs.getString("assigned_by_name"));
        if (hasColumn(rs, "supplier_name")) {
            assignment.setSupplierName(rs.getString("supplier_name"));
        }
        return assignment;
    }

    private boolean hasColumn(ResultSet rs, String columnName) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            if (meta.getColumnName(i).equalsIgnoreCase(columnName)) {
                return true;
            }
        }
        return false;
    }

    private List<DeliveryProductData> getAvailableProducts(int deliveryId) throws SQLException {
        List<DeliveryProductData> products = new ArrayList<>();
        String sql = "SELECT dp.product_id, p.name as product_name, p.unit, dp.quantity as total, dp.quantity_used as used, (dp.quantity - dp.quantity_used) as available FROM delivery_products dp JOIN product p ON dp.product_id = p.product_id WHERE dp.delivery_id = ? ORDER BY p.name";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, deliveryId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    DeliveryProductData product = new DeliveryProductData();
                    product.setProductId(rs.getInt("product_id"));
                    product.setProductName(rs.getString("product_name"));
                    product.setUnit(rs.getString("unit"));
                    product.setQuantity(rs.getInt("available"));
                    products.add(product);
                }
            }
        }
        return products;
    }

    private String createAssignment(Map<String, String> data) throws SQLException {
        int deliveryId = Integer.parseInt(data.get("delivery_id"));
        int productId = Integer.parseInt(data.get("product_id"));
        int requestedQuantity = Integer.parseInt(data.get("quantity"));

        dbConnection.setAutoCommit(false);

        try {
            String checkSql = "SELECT (quantity - quantity_used) as available FROM delivery_products WHERE delivery_id = ? AND product_id = ? FOR UPDATE";
            int available = 0;

            try (PreparedStatement checkStmt = dbConnection.prepareStatement(checkSql)) {
                checkStmt.setInt(1, deliveryId);
                checkStmt.setInt(2, productId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (!rs.next()) {
                        return "Товар не найден";
                    }
                    available = rs.getInt("available");
                }
            }

            if (available < requestedQuantity) {
                return "Недостаточно товара. Доступно: " + available;
            }

            String sql = "INSERT INTO delivery_assignments (delivery_id, product_id, quantity, from_location, to_location, assigned_by, status) VALUES (?, ?, ?, 'приемка', ?, ?, 'ожидает выполнения')";
            int assignmentId = 0;

            try (PreparedStatement stmt = dbConnection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                stmt.setInt(1, deliveryId);
                stmt.setInt(2, productId);
                stmt.setInt(3, requestedQuantity);
                stmt.setString(4, data.get("to_location"));
                stmt.setInt(5, Integer.parseInt(data.get("assigned_by")));
                stmt.executeUpdate();

                try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        assignmentId = generatedKeys.getInt(1);
                    }
                }
            }

            String updateSql = "UPDATE delivery_products SET quantity_used = quantity_used + ? WHERE delivery_id = ? AND product_id = ?";
            try (PreparedStatement updateStmt = dbConnection.prepareStatement(updateSql)) {
                updateStmt.setInt(1, requestedQuantity);
                updateStmt.setInt(2, deliveryId);
                updateStmt.setInt(3, productId);
                updateStmt.executeUpdate();
            }

            String checkAssignmentsSql = "SELECT COUNT(*) as assignment_count FROM delivery_assignments WHERE delivery_id = ?";
            try (PreparedStatement checkStmt = dbConnection.prepareStatement(checkAssignmentsSql)) {
                checkStmt.setInt(1, deliveryId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next() && rs.getInt("assignment_count") == 1) {
                        // Это первое задание - меняем статус доставки
                        String deliverySql = "UPDATE delivery SET status = 'в обработке' WHERE delivery_id = ? AND status = 'ожидает'";
                        try (PreparedStatement deliveryStmt = dbConnection.prepareStatement(deliverySql)) {
                            deliveryStmt.setInt(1, deliveryId);
                            deliveryStmt.executeUpdate();
                        }
                    }
                }
            }

            dbConnection.commit();
            return String.valueOf(assignmentId);
        } catch (SQLException e) {
            dbConnection.rollback();
            return "Ошибка: " + e.getMessage();
        } finally {
            dbConnection.setAutoCommit(true);
        }
    }

    private List<MovementData> getMovements() throws SQLException {
        return getMovementsInternal(null);
    }

    private List<MovementData> getMovementsByUser(int userId) throws SQLException {
        return getMovementsInternal(userId);
    }

    private List<MovementData> getMovementsInternal(Integer userId) throws SQLException {
        List<MovementData> movements = new ArrayList<>();
        String sql = "SELECT m.*, p.name as product_name, u.username as user_name FROM movement m JOIN product p ON m.product_id = p.product_id JOIN user u ON m.user_id = u.user_id";
        if (userId != null) {
            sql += " WHERE m.user_id = ?";
        }
        sql += " ORDER BY m.movement_date DESC";

        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            if (userId != null) {
                stmt.setInt(1, userId);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movements.add(createMovementFromResultSet(rs));
                }
            }
        }
        return movements;
    }

    private MovementData createMovementFromResultSet(ResultSet rs) throws SQLException {
        MovementData movement = new MovementData();
        movement.setMovementId(rs.getInt("movement_id"));
        movement.setProductId(rs.getInt("product_id"));
        movement.setUserId(rs.getInt("user_id"));
        movement.setFromLocation(rs.getString("from_location"));
        movement.setToLocation(rs.getString("to_location"));
        movement.setMovementDate(rs.getTimestamp("movement_date"));
        movement.setStatus(rs.getString("status"));
        movement.setQuantity(rs.getInt("quantity"));
        movement.setAssignmentId(rs.getObject("assignment_id") != null ? rs.getInt("assignment_id") : null);
        movement.setProductName(rs.getString("product_name"));
        movement.setUserName(rs.getString("user_name"));
        return movement;
    }

    private String createMovement(Map<String, String> data) throws SQLException {
        String sql = "INSERT INTO movement (product_id, user_id, from_location, to_location, quantity, status, assignment_id, movement_date) VALUES (?, ?, ?, ?, ?, ?, ?, NOW())";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setInt(1, Integer.parseInt(data.get("product_id")));
            stmt.setInt(2, Integer.parseInt(data.get("user_id")));
            stmt.setString(3, data.get("from_location"));
            stmt.setString(4, data.get("to_location"));
            stmt.setInt(5, Integer.parseInt(data.get("quantity")));
            stmt.setString(6, data.getOrDefault("status", "в работе"));

            String assignmentIdStr = data.get("assignment_id");
            if (assignmentIdStr != null && !assignmentIdStr.isEmpty()) {
                stmt.setInt(7, Integer.parseInt(assignmentIdStr));
            } else {
                stmt.setNull(7, Types.INTEGER);
            }

            return stmt.executeUpdate() > 0 ? "Перемещение создано" : "Ошибка";
        }
    }

    private String completeAssignment(Map<String, String> data) throws SQLException {
        int assignmentId = Integer.parseInt(data.get("assignment_id"));
        int userId = Integer.parseInt(data.get("user_id"));

        dbConnection.setAutoCommit(false);

        try {
            String selectSql = "SELECT delivery_id, product_id, to_location, from_location, status, quantity FROM delivery_assignments WHERE assignment_id = ? FOR UPDATE";
            int deliveryId = 0;
            int productId = 0;
            String toLocation = "";
            String fromLocation = "";
            String status = "";
            int quantity = 0;

            try (PreparedStatement selectStmt = dbConnection.prepareStatement(selectSql)) {
                selectStmt.setInt(1, assignmentId);
                try (ResultSet rs = selectStmt.executeQuery()) {
                    if (!rs.next()) {
                        dbConnection.rollback();
                        return "Задание не найдено";
                    }
                    deliveryId = rs.getInt("delivery_id");
                    productId = rs.getInt("product_id");
                    toLocation = rs.getString("to_location");
                    fromLocation = rs.getString("from_location");
                    status = rs.getString("status");
                    quantity = rs.getInt("quantity");
                }
            }

            if ("выполнено".equals(status)) {
                dbConnection.rollback();
                return "Задание уже выполнено";
            }

            String updateAssignmentSql = "UPDATE delivery_assignments SET status = 'выполнено', assigned_to = ?, completed_date = NOW() WHERE assignment_id = ?";
            try (PreparedStatement updateStmt = dbConnection.prepareStatement(updateAssignmentSql)) {
                updateStmt.setInt(1, userId);
                updateStmt.setInt(2, assignmentId);
                if (updateStmt.executeUpdate() == 0) {
                    dbConnection.rollback();
                    return "Ошибка";
                }
            }

            String insertMovementSql = "INSERT INTO movement (product_id, user_id, from_location, to_location, quantity, status, assignment_id, movement_date) VALUES (?, ?, ?, ?, ?, 'завершено', ?, NOW())";
            try (PreparedStatement moveStmt = dbConnection.prepareStatement(insertMovementSql)) {
                moveStmt.setInt(1, productId);
                moveStmt.setInt(2, userId);
                moveStmt.setString(3, fromLocation);
                moveStmt.setString(4, toLocation);
                moveStmt.setInt(5, quantity);
                moveStmt.setInt(6, assignmentId);

                if (moveStmt.executeUpdate() == 0) {
                    dbConnection.rollback();
                    return "Ошибка";
                }
            }

            String checkAssignmentsSql = "SELECT COUNT(*) as pending FROM delivery_assignments WHERE delivery_id = ? AND status != 'выполнено'";
            try (PreparedStatement checkStmt = dbConnection.prepareStatement(checkAssignmentsSql)) {
                checkStmt.setInt(1, deliveryId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next() && rs.getInt("pending") == 0) {
                        // Все задания выполнены, проверяем все ли товары распределены
                        String checkProductsSql = "SELECT SUM(quantity) as total_quantity, SUM(quantity_used) as total_used FROM delivery_products WHERE delivery_id = ?";
                        try (PreparedStatement checkProductsStmt = dbConnection.prepareStatement(checkProductsSql)) {
                            checkProductsStmt.setInt(1, deliveryId);
                            try (ResultSet rs2 = checkProductsStmt.executeQuery()) {
                                if (rs2.next()) {
                                    int totalQuantity = rs2.getInt("total_quantity");
                                    int totalUsed = rs2.getInt("total_used");

                                    if (totalUsed >= totalQuantity && totalQuantity > 0) {
                                        String deliverySql = "UPDATE delivery SET status = 'обработана' WHERE delivery_id = ?";
                                        try (PreparedStatement deliveryStmt = dbConnection.prepareStatement(deliverySql)) {
                                            deliveryStmt.setInt(1, deliveryId);
                                            deliveryStmt.executeUpdate();
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            dbConnection.commit();
            return "Задание выполнено: " + quantity + " шт.";

        } catch (SQLException e) {
            dbConnection.rollback();
            throw e;
        } finally {
            dbConnection.setAutoCommit(true);
        }
    }

    private String updateMovementStatus(Map<String, String> data) throws SQLException {
        String sql = "UPDATE movement SET status = ? WHERE movement_id = ?";
        try (PreparedStatement stmt = dbConnection.prepareStatement(sql)) {
            stmt.setString(1, data.get("status"));
            stmt.setInt(2, Integer.parseInt(data.get("movement_id")));
            return stmt.executeUpdate() > 0 ? "Статус обновлен" : "Ошибка";
        }
    }

    private Map<String, Object> getStatistics() throws SQLException {
        Map<String, Object> stats = new HashMap<>();
        String sql = "SELECT (SELECT COUNT(*) FROM user) as users, (SELECT COUNT(*) FROM delivery) as deliveries, (SELECT COUNT(*) FROM delivery_assignments WHERE status = 'ожидает выполнения') as pending_assignments, (SELECT COUNT(*) FROM delivery_assignments WHERE status = 'выполнено') as completed_assignments, (SELECT COUNT(*) FROM movement) as movements, (SELECT COUNT(*) FROM product) as products";

        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                stats.put("users", rs.getInt("users"));
                stats.put("deliveries", rs.getInt("deliveries"));
                stats.put("pending_assignments", rs.getInt("pending_assignments"));
                stats.put("completed_assignments", rs.getInt("completed_assignments"));
                stats.put("movements", rs.getInt("movements"));
                stats.put("products", rs.getInt("products"));
            }
        }

        stats.put("delivery_stats", getStatsByGroup("delivery", "status"));
        stats.put("assignment_stats", getStatsByGroup("delivery_assignments", "status"));

        return stats;
    }

    private Map<String, Integer> getStatsByGroup(String table, String column) throws SQLException {
        Map<String, Integer> stats = new HashMap<>();
        String sql = "SELECT " + column + ", COUNT(*) as count FROM " + table + " GROUP BY " + column;
        try (Statement stmt = dbConnection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                stats.put(rs.getString(column), rs.getInt("count"));
            }
        }
        return stats;
    }
}