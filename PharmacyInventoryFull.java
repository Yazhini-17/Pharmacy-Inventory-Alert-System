import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Scanner;

public class PharmacyInventoryFull {

    static Scanner sc = new Scanner(System.in);
    static DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    static Connection conn;
    static String currentRole = ""; // admin or staff

    public static void main(String[] args) {
        try {
            // Connect to MySQL
            conn = DriverManager.getConnection(
                    "jdbc:mysql://localhost:3306/pharmacyDB", "root", "root"); // change username/password

            // Staff Login
            if (!login()) return;

            boolean running = true;
            while (running) {
                printMenu();
                String choice = sc.nextLine().trim();
                switch (choice) {
                    case "1": addMedicine(); break;
                    case "2": addBatch(); break;
                    case "3": showInventory(); break;
                    case "4": issueMedicine(); break;
                    case "5": receiveIntoBatch(); break;
                    case "6": expiryAlerts(); break;
                    case "7": lowStockAlerts(); break;
                    case "8":
                        if (currentRole.equals("admin")) addNewStaff();
                        else System.out.println("Access denied. Admin only.");
                        break;
                    case "0": running = false; break;
                    default: System.out.println("Invalid option. Try again."); break;
                }
            }

            conn.close();
            System.out.println("Logged out. Goodbye!");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    static boolean login() {
        System.out.println("====== PHARMACY STAFF LOGIN ======");
        while (true) {
            System.out.print("Staff ID: ");
            String id = sc.nextLine().trim();
            System.out.print("Password: ");
            String pwd = sc.nextLine().trim();

            try {
                PreparedStatement ps = conn.prepareStatement(
                        "SELECT * FROM staff WHERE staff_id=? AND password=?");
                ps.setString(1, id);
                ps.setString(2, pwd);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    currentRole = rs.getString("role");
                    System.out.println("Login successful. Role: " + currentRole);
                    return true;
                } else {
                    System.out.println("Invalid ID or Password. Try again.\n");
                }
            } catch (SQLException e) {
                e.printStackTrace();
                return false;
            }
        }
    }

    static void printMenu() {
        System.out.println("\n--- Pharmacy Inventory ---");
        System.out.println("1. Add Medicine");
        System.out.println("2. Add Batch");
        System.out.println("3. Show Inventory");
        System.out.println("4. Issue Medicine");
        System.out.println("5. Receive Medicine");
        System.out.println("6. Expiry Alerts");
        System.out.println("7. Low-stock Alerts");
        System.out.println("8. Add New Staff (Admin only)");
        System.out.println("0. Exit");
        System.out.print("Choose: ");
    }

    // --- Staff Methods ---
    static void addNewStaff() {
        try {
            System.out.print("Enter new Staff ID: ");
            String newId = sc.nextLine().trim();

            PreparedStatement check = conn.prepareStatement("SELECT * FROM staff WHERE staff_id=?");
            check.setString(1, newId);
            ResultSet rs = check.executeQuery();
            if (rs.next()) {
                System.out.println("Staff ID already exists.");
                return;
            }

            System.out.print("Enter Password: ");
            String pwd = sc.nextLine().trim();
            System.out.print("Enter Role (admin/staff): ");
            String role = sc.nextLine().trim();
            if (!role.equals("admin") && !role.equals("staff")) role = "staff";

            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO staff (staff_id,password,role) VALUES (?,?,?)");
            ps.setString(1, newId);
            ps.setString(2, pwd);
            ps.setString(3, role);
            ps.executeUpdate();
            System.out.println("New staff created. ID: " + newId + " Role: " + role);

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // --- Medicine Methods ---
    static void addMedicine() {
        try {
            System.out.print("Medicine Name: ");
            String name = sc.nextLine().trim();
            System.out.print("Generic Name: ");
            String generic = sc.nextLine().trim();
            System.out.print("Manufacturer: ");
            String man = sc.nextLine().trim();
            System.out.print("Reorder Threshold: ");
            int threshold = Integer.parseInt(sc.nextLine().trim());

            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO medicines (name,generic,manufacturer,reorder_threshold) VALUES (?,?,?,?)");
            ps.setString(1, name);
            ps.setString(2, generic);
            ps.setString(3, man);
            ps.setInt(4, threshold);
            ps.executeUpdate();
            System.out.println("Medicine added successfully.");
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    static void addBatch() {
        try {
            showMedicines();
            System.out.print("Enter Medicine ID: ");
            int medId = Integer.parseInt(sc.nextLine().trim());

            System.out.print("Batch No: ");
            String bno = sc.nextLine().trim();
            System.out.print("MFG Date (yyyy-MM-dd): ");
            LocalDate mfg = LocalDate.parse(sc.nextLine().trim(), df);
            System.out.print("EXP Date (yyyy-MM-dd): ");
            LocalDate exp = LocalDate.parse(sc.nextLine().trim(), df);
            System.out.print("Quantity: ");
            int qty = Integer.parseInt(sc.nextLine().trim());
            System.out.print("Cost per unit: ");
            double cost = Double.parseDouble(sc.nextLine().trim());

            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO batches (med_id,batch_no,mfg_date,exp_date,qty,cost) VALUES (?,?,?,?,?,?)");
            ps.setInt(1, medId);
            ps.setString(2, bno);
            ps.setDate(3, Date.valueOf(mfg));
            ps.setDate(4, Date.valueOf(exp));
            ps.setInt(5, qty);
            ps.setDouble(6, cost);
            ps.executeUpdate();
            System.out.println("Batch added successfully.");
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    static void showInventory() {
        try {
            Statement st = conn.createStatement();
            ResultSet rs = st.executeQuery(
                    "SELECT m.med_id, m.name, m.generic, m.manufacturer, m.reorder_threshold, " +
                    "b.batch_id, b.batch_no, b.mfg_date, b.exp_date, b.qty, b.cost " +
                    "FROM medicines m LEFT JOIN batches b ON m.med_id = b.med_id " +
                    "ORDER BY m.med_id, b.exp_date");

            int lastMed = -1;
            while (rs.next()) {
                int medId = rs.getInt("med_id");
                if (medId != lastMed) {
                    System.out.println("\nMedicine ID " + medId + " | " + rs.getString("name") +
                            " | Generic: " + rs.getString("generic") +
                            " | Mfr: " + rs.getString("manufacturer") +
                            " | Reorder: " + rs.getInt("reorder_threshold"));
                    System.out.printf("  %-6s %-10s %-12s %-12s %-6s %-8s%n", "BatchId","BatchNo","MFG","EXP","Qty","Cost");
                    lastMed = medId;
                }
                int batchId = rs.getInt("batch_id");
                if (batchId > 0) {
                    System.out.printf("  %-6d %-10s %-12s %-12s %-6d %-8.2f%n",
                            batchId,
                            rs.getString("batch_no"),
                            rs.getDate("mfg_date").toString(),
                            rs.getDate("exp_date").toString(),
                            rs.getInt("qty"),
                            rs.getDouble("cost"));
                }
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    static void issueMedicine() {
        try {
            showMedicines();
            System.out.print("Enter Medicine ID: ");
            int medId = Integer.parseInt(sc.nextLine().trim());
            System.out.print("Quantity to issue: ");
            int qtyToIssue = Integer.parseInt(sc.nextLine().trim());

            PreparedStatement ps = conn.prepareStatement(
                    "SELECT batch_id, qty FROM batches WHERE med_id=? AND qty>0 ORDER BY exp_date");
            ps.setInt(1, medId);
            ResultSet rs = ps.executeQuery();

            int remaining = qtyToIssue;
            while (rs.next() && remaining > 0) {
                int batchId = rs.getInt("batch_id");
                int batchQty = rs.getInt("qty");
                int take = Math.min(batchQty, remaining);

                PreparedStatement upd = conn.prepareStatement("UPDATE batches SET qty=qty-? WHERE batch_id=?");
                upd.setInt(1, take);
                upd.setInt(2, batchId);
                upd.executeUpdate();

                System.out.println("Issued " + take + " from batch " + batchId);
                remaining -= take;
            }

            if (remaining > 0) System.out.println("Not enough stock. Remaining: " + remaining);
            else System.out.println("Issue completed successfully.");

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    static void receiveIntoBatch() { addBatch(); }

    static void expiryAlerts() {
        try {
            System.out.print("Show batches expiring within N days: ");
            int days = Integer.parseInt(sc.nextLine().trim());
            LocalDate today = LocalDate.now();

            PreparedStatement ps = conn.prepareStatement(
                    "SELECT b.batch_id, b.batch_no, b.exp_date, b.qty, m.name " +
                    "FROM batches b JOIN medicines m ON b.med_id=m.med_id WHERE b.qty>0");
            ResultSet rs = ps.executeQuery();
            boolean any = false;

            while (rs.next()) {
                LocalDate exp = rs.getDate("exp_date").toLocalDate();
                long diff = ChronoUnit.DAYS.between(today, exp);
                if (diff >= 0 && diff <= days) {
                    any = true;
                    System.out.println("Med: " + rs.getString("name") +
                            " | Batch: " + rs.getString("batch_no") +
                            " | Exp: " + exp + " | Qty: " + rs.getInt("qty") +
                            " | Days left: " + diff);
                }
            }
            if (!any) System.out.println("No batches expiring within " + days + " days.");
        } catch (Exception e) { System.out.println("Error: " + e.getMessage()); }
    }

    static void lowStockAlerts() {
        try {
            PreparedStatement ps = conn.prepareStatement(
                    "SELECT m.med_id, m.name, IFNULL(SUM(b.qty),0) as total, m.reorder_threshold " +
                    "FROM medicines m LEFT JOIN batches b ON m.med_id=b.med_id " +
                    "GROUP BY m.med_id HAVING total <= m.reorder_threshold");
            ResultSet rs = ps.executeQuery();
            boolean any = false;
            while (rs.next()) {
                any = true;
                System.out.println("ID: " + rs.getInt("med_id") +
                        " | " + rs.getString("name") +
                        " | Qty: " + rs.getInt("total") +
                        " | Threshold: " + rs.getInt("reorder_threshold"));
            }
            if (!any) System.out.println("No low stock medicines.");
        } catch (Exception e) { System.out.println("Error: " + e.getMessage()); }
    }

    static void showMedicines() {
        try {
            Statement st = conn.createStatement();
            ResultSet rs = st.executeQuery("SELECT * FROM medicines");
            System.out.println("Medicines:");
            while (rs.next()) {
                System.out.println("ID " + rs.getInt("med_id") + " | " + rs.getString("name"));
            }
        } catch (Exception e) { System.out.println("Error: " + e.getMessage()); }
    }
}
