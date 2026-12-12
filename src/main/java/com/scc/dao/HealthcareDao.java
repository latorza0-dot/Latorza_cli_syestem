package com.scc.dao;

import com.scc.model.Appointment;
import com.scc.model.HealthService;
import com.scc.model.PatientProfile;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class HealthcareDao {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public HealthcareDao() {
        ensureTablesAndSeedData();
    }

    public final void ensureTablesAndSeedData() {
        String createPatientProfiles = """
            CREATE TABLE IF NOT EXISTS patient_profiles (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                user_id INTEGER UNIQUE NOT NULL,
                full_name TEXT NOT NULL,
                age INTEGER NOT NULL,
                sex TEXT NOT NULL,
                purok_or_address TEXT NOT NULL,
                contact_number TEXT NOT NULL,
                blood_type TEXT NOT NULL,
                medical_notes TEXT,
                FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
            );
        """;

        String createHealthServices = """
            CREATE TABLE IF NOT EXISTS health_services (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                service_name TEXT UNIQUE NOT NULL,
                category TEXT NOT NULL,
                duration_minutes INTEGER NOT NULL,
                provider_name TEXT NOT NULL,
                active INTEGER NOT NULL DEFAULT 1
            );
        """;

        String createAppointments = """
            CREATE TABLE IF NOT EXISTS appointments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                patient_user_id INTEGER NOT NULL,
                service_id INTEGER NOT NULL,
                appointment_date TEXT NOT NULL,
                time_slot TEXT NOT NULL,
                status TEXT NOT NULL,
                chief_complaint TEXT NOT NULL,
                staff_remarks TEXT,
                created_at TEXT NOT NULL,
                FOREIGN KEY (patient_user_id) REFERENCES users(id) ON DELETE CASCADE,
                FOREIGN KEY (service_id) REFERENCES health_services(id) ON DELETE RESTRICT
            );
        """;

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createPatientProfiles);
            stmt.execute(createHealthServices);
            stmt.execute(createAppointments);
            seedDefaultServices(conn);
        } catch (SQLException e) {
            System.err.println("Error initializing healthcare tables: " + e.getMessage());
        }
    }

    private void seedDefaultServices(Connection conn) {
        String countSql = "SELECT COUNT(*) FROM health_services";
        String insertSql = """
            INSERT INTO health_services(service_name, category, duration_minutes, provider_name, active) VALUES
            ('General Medical Consultation', 'Outpatient', 20, 'Brgy. Rural Health Physician', 1),
            ('Immunization & Vaccination', 'Preventive', 15, 'Brgy. Midwife / BHW Team', 1),
            ('Maternal & Prenatal Care', 'Maternal', 30, 'Brgy. Public Health Nurse', 1),
            ('Child Growth & Nutrition Check', 'Pediatric', 20, 'Brgy. Nutrition & Health Worker', 1),
            ('BP, Blood Sugar & Vital Check', 'Screening', 15, 'Brgy. Health Station Staff', 1),
            ('Dental & Oral Health Checkup', 'Dental', 25, 'Brgy. Dental Aide / Doctor', 1)
        """;

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(countSql)) {
            if (rs.next() && rs.getInt(1) == 0) {
                stmt.executeUpdate(insertSql);
            }
        } catch (SQLException e) {
            System.err.println("Error seeding health services: " + e.getMessage());
        }
    }

    public PatientProfile getProfileByUserId(int userId) {
        String sql = """
            SELECT id, user_id, full_name, age, sex, purok_or_address, contact_number, blood_type, medical_notes
            FROM patient_profiles WHERE user_id = ?
        """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, userId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapProfile(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching patient profile: " + e.getMessage());
        }
        return null;
    }

    public boolean saveOrUpdateProfile(int userId, String fullName, int age, String sex,
                                       String purokOrAddress, String contactNumber,
                                       String bloodType, String medicalNotes) {
        PatientProfile existing = getProfileByUserId(userId);
        if (existing == null) {
            String insertSql = """
                INSERT INTO patient_profiles(user_id, full_name, age, sex, purok_or_address, contact_number, blood_type, medical_notes)
                VALUES(?, ?, ?, ?, ?, ?, ?, ?)
            """;
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                pstmt.setInt(1, userId);
                pstmt.setString(2, fullName);
                pstmt.setInt(3, age);
                pstmt.setString(4, sex);
                pstmt.setString(5, purokOrAddress);
                pstmt.setString(6, contactNumber);
                pstmt.setString(7, bloodType);
                pstmt.setString(8, medicalNotes);
                return pstmt.executeUpdate() > 0;
            } catch (SQLException e) {
                System.err.println("Error creating patient profile: " + e.getMessage());
                return false;
            }
        } else {
            String updateSql = """
                UPDATE patient_profiles
                SET full_name = ?, age = ?, sex = ?, purok_or_address = ?, contact_number = ?, blood_type = ?, medical_notes = ?
                WHERE user_id = ?
            """;
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
                pstmt.setString(1, fullName);
                pstmt.setInt(2, age);
                pstmt.setString(3, sex);
                pstmt.setString(4, purokOrAddress);
                pstmt.setString(5, contactNumber);
                pstmt.setString(6, bloodType);
                pstmt.setString(7, medicalNotes);
                pstmt.setInt(8, userId);
                return pstmt.executeUpdate() > 0;
            } catch (SQLException e) {
                System.err.println("Error updating patient profile: " + e.getMessage());
                return false;
            }
        }
    }

    public List<PatientProfile> getAllProfiles() {
        List<PatientProfile> list = new ArrayList<>();
        String sql = """
            SELECT id, user_id, full_name, age, sex, purok_or_address, contact_number, blood_type, medical_notes
            FROM patient_profiles ORDER BY full_name ASC
        """;
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapProfile(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error listing patient profiles: " + e.getMessage());
        }
        return list;
    }

    private PatientProfile mapProfile(ResultSet rs) throws SQLException {
        return new PatientProfile(
                rs.getInt("id"),
                rs.getInt("user_id"),
                rs.getString("full_name"),
                rs.getInt("age"),
                rs.getString("sex"),
                rs.getString("purok_or_address"),
                rs.getString("contact_number"),
                rs.getString("blood_type"),
                rs.getString("medical_notes") == null ? "" : rs.getString("medical_notes")
        );
    }

    public List<HealthService> getAllServices(boolean activeOnly) {
        List<HealthService> services = new ArrayList<>();
        String sql = activeOnly
                ? "SELECT id, service_name, category, duration_minutes, provider_name, active FROM health_services WHERE active = 1 ORDER BY id ASC"
                : "SELECT id, service_name, category, duration_minutes, provider_name, active FROM health_services ORDER BY id ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                services.add(new HealthService(
                        rs.getInt("id"),
                        rs.getString("service_name"),
                        rs.getString("category"),
                        rs.getInt("duration_minutes"),
                        rs.getString("provider_name"),
                        rs.getInt("active") == 1
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error loading health services: " + e.getMessage());
        }
        return services;
    }

    public HealthService getServiceById(int serviceId) {
        String sql = "SELECT id, service_name, category, duration_minutes, provider_name, active FROM health_services WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, serviceId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new HealthService(
                            rs.getInt("id"),
                            rs.getString("service_name"),
                            rs.getString("category"),
                            rs.getInt("duration_minutes"),
                            rs.getString("provider_name"),
                            rs.getInt("active") == 1
                    );
                }
            }
        } catch (SQLException e) {
            System.err.println("Error finding health service: " + e.getMessage());
        }
        return null;
    }

    public boolean addService(String name, String category, int durationMinutes, String providerName) {
        String sql = "INSERT INTO health_services(service_name, category, duration_minutes, provider_name, active) VALUES(?, ?, ?, ?, 1)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, name);
            pstmt.setString(2, category);
            pstmt.setInt(3, durationMinutes);
            pstmt.setString(4, providerName);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error adding health service: " + e.getMessage());
            return false;
        }
    }

    public boolean toggleServiceActive(int serviceId, boolean active) {
        String sql = "UPDATE health_services SET active = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, active ? 1 : 0);
            pstmt.setInt(2, serviceId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating service status: " + e.getMessage());
            return false;
        }
    }

    public boolean isSlotTaken(int serviceId, String appointmentDate, String timeSlot) {
        String sql = """
            SELECT COUNT(*) FROM appointments
            WHERE service_id = ? AND appointment_date = ? AND time_slot = ?
              AND status IN ('PENDING', 'APPROVED')
        """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, serviceId);
            pstmt.setString(2, appointmentDate);
            pstmt.setString(3, timeSlot);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("Error checking slot availability: " + e.getMessage());
            return true;
        }
    }

    public int bookAppointment(int patientUserId, int serviceId, String appointmentDate,
                               String timeSlot, String chiefComplaint) {
        String sql = """
            INSERT INTO appointments(patient_user_id, service_id, appointment_date, time_slot, status, chief_complaint, staff_remarks, created_at)
            VALUES(?, ?, ?, ?, 'PENDING', ?, '', ?)
        """;
        String now = LocalDateTime.now().format(FORMATTER);
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setInt(1, patientUserId);
            pstmt.setInt(2, serviceId);
            pstmt.setString(3, appointmentDate);
            pstmt.setString(4, timeSlot);
            pstmt.setString(5, chiefComplaint);
            pstmt.setString(6, now);

            int rows = pstmt.executeUpdate();
            if (rows > 0) {
                try (ResultSet keys = pstmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getInt(1);
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("Error booking appointment: " + e.getMessage());
        }
        return -1;
    }

    public List<Appointment> getAppointmentsByPatient(int patientUserId) {
        String sql = """
            SELECT a.id, a.patient_user_id,
                   COALESCE(p.full_name, u.username) AS patient_name,
                   a.service_id, s.service_name,
                   a.appointment_date, a.time_slot, a.status,
                   a.chief_complaint, a.staff_remarks, a.created_at
            FROM appointments a
            JOIN users u ON a.patient_user_id = u.id
            LEFT JOIN patient_profiles p ON a.patient_user_id = p.user_id
            JOIN health_services s ON a.service_id = s.id
            WHERE a.patient_user_id = ?
            ORDER BY a.appointment_date DESC, a.id DESC
        """;
        List<Appointment> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, patientUserId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAppointment(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching patient appointments: " + e.getMessage());
        }
        return list;
    }

    public List<Appointment> getAllAppointments(String statusFilter) {
        boolean filterByStatus = statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter);
        String sql = """
            SELECT a.id, a.patient_user_id,
                   COALESCE(p.full_name, u.username) AS patient_name,
                   a.service_id, s.service_name,
                   a.appointment_date, a.time_slot, a.status,
                   a.chief_complaint, a.staff_remarks, a.created_at
            FROM appointments a
            JOIN users u ON a.patient_user_id = u.id
            LEFT JOIN patient_profiles p ON a.patient_user_id = p.user_id
            JOIN health_services s ON a.service_id = s.id
        """ + (filterByStatus ? " WHERE a.status = ? " : " ") +
                " ORDER BY a.appointment_date ASC, a.id ASC";

        List<Appointment> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (filterByStatus) {
                pstmt.setString(1, statusFilter.toUpperCase());
            }
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapAppointment(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching appointments: " + e.getMessage());
        }
        return list;
    }

    public Appointment getAppointmentById(int appointmentId) {
        String sql = """
            SELECT a.id, a.patient_user_id,
                   COALESCE(p.full_name, u.username) AS patient_name,
                   a.service_id, s.service_name,
                   a.appointment_date, a.time_slot, a.status,
                   a.chief_complaint, a.staff_remarks, a.created_at
            FROM appointments a
            JOIN users u ON a.patient_user_id = u.id
            LEFT JOIN patient_profiles p ON a.patient_user_id = p.user_id
            JOIN health_services s ON a.service_id = s.id
            WHERE a.id = ?
        """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, appointmentId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapAppointment(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("Error fetching appointment by ID: " + e.getMessage());
        }
        return null;
    }

    public boolean updateAppointmentStatus(int appointmentId, String newStatus, String remarks) {
        String sql = "UPDATE appointments SET status = ?, staff_remarks = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newStatus.toUpperCase());
            pstmt.setString(2, remarks);
            pstmt.setInt(3, appointmentId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error updating appointment status: " + e.getMessage());
            return false;
        }
    }

    public boolean rescheduleAppointment(int appointmentId, String newDate, String newTimeSlot) {
        String sql = "UPDATE appointments SET appointment_date = ?, time_slot = ?, status = 'PENDING' WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newDate);
            pstmt.setString(2, newTimeSlot);
            pstmt.setInt(3, appointmentId);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error rescheduling appointment: " + e.getMessage());
            return false;
        }
    }

    private Appointment mapAppointment(ResultSet rs) throws SQLException {
        return new Appointment(
                rs.getInt("id"),
                rs.getInt("patient_user_id"),
                rs.getString("patient_name"),
                rs.getInt("service_id"),
                rs.getString("service_name"),
                rs.getString("appointment_date"),
                rs.getString("time_slot"),
                rs.getString("status"),
                rs.getString("chief_complaint"),
                rs.getString("staff_remarks") == null ? "" : rs.getString("staff_remarks"),
                rs.getString("created_at")
        );
    }
}