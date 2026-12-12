package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.HealthcareDao;
import com.scc.model.Appointment;
import com.scc.model.HealthService;
import com.scc.model.PatientProfile;
import com.scc.model.user;

import java.util.List;
import java.util.Scanner;

public class HealthcareStaffMenu {

    private final HealthcareDao healthcareDao;
    private final ActivityLogDao logDao;
    private final Scanner scanner;

    public HealthcareStaffMenu(Scanner scanner) {
        this.healthcareDao = new HealthcareDao();
        this.logDao = new ActivityLogDao();
        this.scanner = scanner;
    }

    public void display(user staffUser) {
        boolean running = true;
        while (running) {
            System.out.println("\n==========================================");
            System.out.println("  BRGY. HEALTHCARE - STAFF / CLINIC PORTAL");
            System.out.println("==========================================");
            System.out.println("1. View Pending Appointments");
            System.out.println("2. View All Appointments");
            System.out.println("3. Approve / Decline / Complete Appointment");
            System.out.println("4. View Patient Health Profiles");
            System.out.println("5. Manage Clinic Health Services");
            System.out.println("6. Logout");
            System.out.print("Choose an option (1-6): ");

            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> displayAppointments(healthcareDao.getAllAppointments("PENDING"), "PENDING APPOINTMENTS");
                case "2" -> displayAppointments(healthcareDao.getAllAppointments("ALL"), "ALL APPOINTMENTS");
                case "3" -> processAppointment(staffUser);
                case "4" -> displayProfiles(healthcareDao.getAllProfiles());
                case "5" -> manageServices(staffUser);
                case "6" -> {
                    logDao.logAction(staffUser.id(), "USER_LOGOUT",
                            "Staff " + staffUser.username() + " (ID: " + staffUser.id() + ") logged out.");
                    System.out.println("Logging out from Clinic Staff Portal...");
                    running = false;
                }
                default -> System.out.println("-> [ERROR] Invalid option. Please choose between 1 and 6.");
            }
        }
    }

    private void processAppointment(user staffUser) {
        displayAppointments(healthcareDao.getAllAppointments("ALL"), "MANAGE APPOINTMENTS");
        int apptId = readIntInput("Enter Appointment ID to update (or 0 to cancel): ");
        if (apptId == 0) {
            return;
        }

        Appointment appt = healthcareDao.getAppointmentById(apptId);
        if (appt == null) {
            System.out.println("-> [ERROR] Appointment ID not found.");
            return;
        }

        System.out.println("\nSelected Appointment #" + appt.id() + " | Patient: " + appt.patientName()
                + " | Service: " + appt.serviceName() + " | " + appt.appointmentDate() + " [" + appt.timeSlot() + "]");
        System.out.println("Current Status: " + appt.status() + " | Complaint: " + appt.chiefComplaint());
        System.out.println("1. APPROVE");
        System.out.println("2. DECLINE");
        System.out.println("3. COMPLETE");
        System.out.println("0. Cancel");
        System.out.print("Select action: ");

        String action = scanner.nextLine().trim();
        String newStatus;
        switch (action) {
            case "1" -> newStatus = "APPROVED";
            case "2" -> newStatus = "DECLINED";
            case "3" -> newStatus = "COMPLETED";
            case "0" -> {
                System.out.println("-> Action cancelled.");
                return;
            }
            default -> {
                System.out.println("-> [ERROR] Invalid selection.");
                return;
            }
        }

        System.out.print("Enter staff / clinical remarks (optional): ");
        String remarks = scanner.nextLine().trim();

        if (healthcareDao.updateAppointmentStatus(apptId, newStatus, remarks)) {
            logDao.logAction(staffUser.id(), "APPT_" + newStatus,
                    "Staff " + staffUser.id() + " set Appt #" + apptId + " to " + newStatus + ".");
            System.out.println("-> Appointment #" + apptId + " marked as " + newStatus + ".");
        } else {
            System.out.println("-> Failed to update appointment.");
        }
    }

    private void manageServices(user staffUser) {
        boolean inServiceMenu = true;
        while (inServiceMenu) {
            System.out.println("\n--- Clinic Health Services ---");
            List<HealthService> services = healthcareDao.getAllServices(false);
            System.out.printf("%-4s | %-30s | %-12s | %-6s | %-8s%n",
                    "ID", "Service Name", "Category", "Mins", "Status");
            System.out.println("----------------------------------------------------------------------");
            for (HealthService s : services) {
                System.out.printf("%-4d | %-30s | %-12s | %-6d | %-8s%n",
                        s.id(), s.serviceName(), s.category(), s.durationMinutes(), s.active() ? "ACTIVE" : "INACTIVE");
            }

            System.out.println("\n1. Add New Health Service");
            System.out.println("2. Toggle Service Active / Inactive");
            System.out.println("3. Back");
            System.out.print("Choose an option: ");

            switch (scanner.nextLine().trim()) {
                case "1" -> {
                    System.out.print("Service Name: ");
                    String name = scanner.nextLine().trim();
                    System.out.print("Category (e.g., Outpatient, Dental, Maternal): ");
                    String category = scanner.nextLine().trim();
                    int mins = readIntInput("Duration in minutes: ");
                    System.out.print("Assigned Provider / Role: ");
                    String provider = scanner.nextLine().trim();
                    if (!name.isBlank() && !category.isBlank() && !provider.isBlank() && mins > 0) {
                        if (healthcareDao.addService(name, category, mins, provider)) {
                            logDao.logAction(staffUser.id(), "SERVICE_ADDED", "Added health service: " + name);
                            System.out.println("-> Health service added.");
                        }
                    } else {
                        System.out.println("-> [ERROR] Please provide valid non-empty service details.");
                    }
                }
                case "2" -> {
                    int id = readIntInput("Enter Service ID to toggle: ");
                    HealthService s = healthcareDao.getServiceById(id);
                    if (s != null && healthcareDao.toggleServiceActive(id, !s.active())) {
                        logDao.logAction(staffUser.id(), "SERVICE_TOGGLED",
                                "Set service #" + id + " active=" + (!s.active()));
                        System.out.println("-> Service status updated.");
                    } else {
                        System.out.println("-> [ERROR] Service ID not found.");
                    }
                }
                case "3" -> inServiceMenu = false;
                default -> System.out.println("-> [ERROR] Invalid option.");
            }
        }
    }

    private void displayProfiles(List<PatientProfile> profiles) {
        System.out.println("\n======================================== PATIENT HEALTH PROFILES ========================================");
        if (profiles.isEmpty()) {
            System.out.println("-> No patient profiles recorded yet.");
            return;
        }
        System.out.printf("%-4s | %-20s | %-8s | %-20s | %-13s | %-6s%n",
                "UID", "Full Name", "Age/Sex", "Purok / Address", "Contact", "Blood");
        System.out.println("--------------------------------------------------------------------------------------------------------");
        for (PatientProfile p : profiles) {
            System.out.printf("%-4d | %-20s | %-8s | %-20s | %-13s | %-6s%n",
                    p.userId(), p.fullName(), p.age() + "/" + p.sex(), p.purokOrAddress(), p.contactNumber(), p.bloodType());
        }
    }

    private void displayAppointments(List<Appointment> appts, String title) {
        System.out.println("\n============================================ " + title + " ============================================");
        if (appts.isEmpty()) {
            System.out.println("-> No appointments found.");
            return;
        }
        System.out.printf("%-4s | %-16s | %-24s | %-10s | %-21s | %-10s%n",
                "ID", "Patient", "Service", "Date", "Time Slot", "Status");
        System.out.println("--------------------------------------------------------------------------------------------------------------");
        for (Appointment a : appts) {
            System.out.printf("%-4d | %-16s | %-24s | %-10s | %-21s | %-10s%n",
                    a.id(), a.patientName(), a.serviceName(), a.appointmentDate(), a.timeSlot(), a.status());
        }
    }

    private int readIntInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(scanner.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("-> [ERROR] Enter a valid number.");
            }
        }
    }
}