package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.HealthcareDao;
import com.scc.model.Appointment;
import com.scc.model.HealthService;
import com.scc.model.PatientProfile;
import com.scc.model.user;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

public class PatientAppointmentMenu {

    private static final String[] TIME_SLOTS = {
            "08:00 AM - 08:30 AM",
            "08:30 AM - 09:00 AM",
            "09:00 AM - 09:30 AM",
            "09:30 AM - 10:00 AM",
            "10:00 AM - 10:30 AM",
            "10:30 AM - 11:00 AM",
            "01:00 PM - 01:30 PM",
            "01:30 PM - 02:00 PM",
            "02:00 PM - 02:30 PM",
            "02:30 PM - 03:00 PM",
            "03:00 PM - 03:30 PM",
            "03:30 PM - 04:00 PM"
    };

    private final HealthcareDao healthcareDao;
    private final ActivityLogDao logDao;
    private final Scanner scanner;

    public PatientAppointmentMenu(Scanner scanner) {
        this.healthcareDao = new HealthcareDao();
        this.logDao = new ActivityLogDao();
        this.scanner = scanner;
    }

    public void display(user currentUser) {
        boolean running = true;
        while (running) {
            System.out.println("\n=========================================");
            System.out.println("  BRGY. HEALTHCARE - PATIENT PORTAL");
            System.out.println("=========================================");
            System.out.println("1. View / Update My Health Profile");
            System.out.println("2. View Available Health Services");
            System.out.println("3. Book an Appointment");
            System.out.println("4. My Appointments & Status");
            System.out.println("5. Reschedule Pending/Approved Appointment");
            System.out.println("6. Cancel Appointment");
            System.out.println("7. Logout");
            System.out.print("Choose an option (1-7): ");

            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> manageProfile(currentUser);
                case "2" -> displayServices(healthcareDao.getAllServices(true));
                case "3" -> bookAppointment(currentUser);
                case "4" -> displayAppointments(healthcareDao.getAppointmentsByPatient(currentUser.id()), "MY APPOINTMENTS");
                case "5" -> rescheduleAppointment(currentUser);
                case "6" -> cancelAppointment(currentUser);
                case "7" -> {
                    logDao.logAction(currentUser.id(), "USER_LOGOUT",
                            "Patient " + currentUser.username() + " (ID: " + currentUser.id() + ") logged out.");
                    System.out.println("Logging out from Patient Portal...");
                    running = false;
                }
                default -> System.out.println("-> [ERROR] Invalid option. Please choose between 1 and 7.");
            }
        }
    }

    private void manageProfile(user currentUser) {
        PatientProfile profile = healthcareDao.getProfileByUserId(currentUser.id());
        if (profile != null) {
            System.out.println("\n--- Current Patient Profile ---");
            System.out.println("Full Name : " + profile.fullName());
            System.out.println("Age / Sex : " + profile.age() + " / " + profile.sex());
            System.out.println("Purok/Addr: " + profile.purokOrAddress());
            System.out.println("Contact   : " + profile.contactNumber());
            System.out.println("Blood Type: " + profile.bloodType());
            System.out.println("Notes     : " + (profile.medicalNotes().isBlank() ? "None" : profile.medicalNotes()));
        } else {
            System.out.println("\n-> No health profile found yet. Let's create one.");
        }

        System.out.print("Update/Enter profile now? (y/n): ");
        if (!scanner.nextLine().trim().equalsIgnoreCase("y")) {
            return;
        }

        System.out.print("Full Name: ");
        String fullName = scanner.nextLine().trim();
        int age = readIntInRange("Age: ", 0, 130);
        System.out.print("Sex (Male/Female/Other): ");
        String sex = scanner.nextLine().trim();
        System.out.print("Purok / Barangay Address: ");
        String address = scanner.nextLine().trim();
        System.out.print("Contact Number: ");
        String contact = scanner.nextLine().trim();
        System.out.print("Blood Type (e.g., O+, A+, B+, AB+, Unknown): ");
        String bloodType = scanner.nextLine().trim();
        System.out.print("Allergies / Medical Notes (optional): ");
        String notes = scanner.nextLine().trim();

        if (fullName.isBlank() || address.isBlank() || contact.isBlank()) {
            System.out.println("-> [ERROR] Full name, address, and contact number are required.");
            return;
        }

        if (healthcareDao.saveOrUpdateProfile(currentUser.id(), fullName, age, sex, address, contact, bloodType, notes)) {
            logDao.logAction(currentUser.id(), "PROFILE_UPDATED",
                    "User " + currentUser.id() + " updated health profile (" + fullName + ").");
            System.out.println("-> Health profile saved successfully!");
        } else {
            System.out.println("-> Failed to save health profile.");
        }
    }

    private void bookAppointment(user currentUser) {
        if (healthcareDao.getProfileByUserId(currentUser.id()) == null) {
            System.out.println("-> [REMINDER] Please complete your Health Profile first so clinic staff have your details.");
            manageProfile(currentUser);
            if (healthcareDao.getProfileByUserId(currentUser.id()) == null) {
                System.out.println("-> Booking cancelled because profile is still incomplete.");
                return;
            }
        }

        List<HealthService> services = healthcareDao.getAllServices(true);
        if (services.isEmpty()) {
            System.out.println("-> No active healthcare services available right now.");
            return;
        }

        displayServices(services);
        int serviceId = readIntInput("Enter Service ID to book (or 0 to cancel): ");
        if (serviceId == 0) {
            System.out.println("-> Booking cancelled.");
            return;
        }

        HealthService selectedService = healthcareDao.getServiceById(serviceId);
        if (selectedService == null || !selectedService.active()) {
            System.out.println("-> [ERROR] Invalid or inactive Service ID.");
            return;
        }

        String dateStr = readFutureOrTodayDate("Enter Appointment Date (YYYY-MM-DD): ");
        if (dateStr == null) {
            System.out.println("-> Booking cancelled.");
            return;
        }

        String slot = chooseAvailableSlot(serviceId, dateStr);
        if (slot == null) {
            System.out.println("-> Booking cancelled.");
            return;
        }

        System.out.print("Chief Complaint / Reason for Visit: ");
        String complaint = scanner.nextLine().trim();
        if (complaint.isBlank()) {
            complaint = "Routine checkup";
        }

        int apptId = healthcareDao.bookAppointment(currentUser.id(), serviceId, dateStr, slot, complaint);
        if (apptId > 0) {
            logDao.logAction(currentUser.id(), "APPT_BOOKED",
                    "Booked Appt #" + apptId + " (" + selectedService.serviceName() + ") on " + dateStr + " [" + slot + "].");
            System.out.println("-> Appointment #" + apptId + " submitted! Status: PENDING staff approval.");
        } else {
            System.out.println("-> Failed to book appointment.");
        }
    }

    private void rescheduleAppointment(user currentUser) {
        List<Appointment> mine = healthcareDao.getAppointmentsByPatient(currentUser.id());
        if (mine.isEmpty()) {
            System.out.println("-> You have no appointments to reschedule.");
            return;
        }
        displayAppointments(mine, "SELECT APPOINTMENT TO RESCHEDULE");

        int apptId = readIntInput("Enter Appointment ID (or 0 to cancel): ");
        if (apptId == 0) {
            return;
        }

        Appointment target = healthcareDao.getAppointmentById(apptId);
        if (target == null || target.patientUserId() != currentUser.id()) {
            System.out.println("-> [ERROR] Appointment not found under your account.");
            return;
        }
        if ("CANCELLED".equalsIgnoreCase(target.status()) || "COMPLETED".equalsIgnoreCase(target.status())) {
            System.out.println("-> [ERROR] Cannot reschedule a " + target.status() + " appointment.");
            return;
        }

        String newDate = readFutureOrTodayDate("Enter New Date (YYYY-MM-DD): ");
        if (newDate == null) {
            return;
        }
        String newSlot = chooseAvailableSlot(target.serviceId(), newDate);
        if (newSlot == null) {
            return;
        }

        if (healthcareDao.rescheduleAppointment(apptId, newDate, newSlot)) {
            logDao.logAction(currentUser.id(), "APPT_RESCHEDULED",
                    "Rescheduled Appt #" + apptId + " to " + newDate + " [" + newSlot + "].");
            System.out.println("-> Appointment #" + apptId + " rescheduled and set to PENDING re-approval.");
        } else {
            System.out.println("-> Failed to reschedule appointment.");
        }
    }

    private void cancelAppointment(user currentUser) {
        List<Appointment> mine = healthcareDao.getAppointmentsByPatient(currentUser.id());
        if (mine.isEmpty()) {
            System.out.println("-> You have no appointments.");
            return;
        }
        displayAppointments(mine, "SELECT APPOINTMENT TO CANCEL");

        int apptId = readIntInput("Enter Appointment ID to cancel (or 0 to abort): ");
        if (apptId == 0) {
            return;
        }

        Appointment target = healthcareDao.getAppointmentById(apptId);
        if (target == null || target.patientUserId() != currentUser.id()) {
            System.out.println("-> [ERROR] Appointment not found under your account.");
            return;
        }
        if ("COMPLETED".equalsIgnoreCase(target.status()) || "CANCELLED".equalsIgnoreCase(target.status())) {
            System.out.println("-> [ERROR] Appointment is already " + target.status() + ".");
            return;
        }

        System.out.print("Confirm cancellation of Appointment #" + apptId + "? (y/n): ");
        if (scanner.nextLine().trim().equalsIgnoreCase("y")) {
            if (healthcareDao.updateAppointmentStatus(apptId, "CANCELLED", "Cancelled by patient")) {
                logDao.logAction(currentUser.id(), "APPT_CANCELLED",
                        "Patient cancelled Appt #" + apptId + ".");
                System.out.println("-> Appointment #" + apptId + " cancelled.");
            }
        }
    }

    private String chooseAvailableSlot(int serviceId, String dateStr) {
        System.out.println("\n--- Time Slots for " + dateStr + " ---");
        for (int i = 0; i < TIME_SLOTS.length; i++) {
            boolean taken = healthcareDao.isSlotTaken(serviceId, dateStr, TIME_SLOTS[i]);
            System.out.printf("%2d. %-22s [%s]%n", (i + 1), TIME_SLOTS[i], taken ? "BOOKED" : "AVAILABLE");
        }
        while (true) {
            int choice = readIntInRange("Select slot number (1-" + TIME_SLOTS.length + ", or 0 to cancel): ", 0, TIME_SLOTS.length);
            if (choice == 0) {
                return null;
            }
            String chosen = TIME_SLOTS[choice - 1];
            if (healthcareDao.isSlotTaken(serviceId, dateStr, chosen)) {
                System.out.println("-> [ERROR] That slot is already booked. Pick an AVAILABLE slot.");
            } else {
                return chosen;
            }
        }
    }

    private String readFutureOrTodayDate(String prompt) {
        while (true) {
            System.out.print(prompt + " (or 'cancel'): ");
            String input = scanner.nextLine().trim();
            if (input.equalsIgnoreCase("cancel") || input.equals("0")) {
                return null;
            }
            try {
                LocalDate parsed = LocalDate.parse(input);
                if (parsed.isBefore(LocalDate.now())) {
                    System.out.println("-> [ERROR] Appointment date cannot be in the past.");
                } else {
                    return parsed.toString();
                }
            } catch (DateTimeParseException e) {
                System.out.println("-> [ERROR] Use format YYYY-MM-DD (e.g., 2026-12-01).");
            }
        }
    }

    private void displayServices(List<HealthService> services) {
        System.out.println("\n====================== AVAILABLE BARANGAY HEALTH SERVICES ======================");
        if (services.isEmpty()) {
            System.out.println("-> No services found.");
            return;
        }
        System.out.printf("%-4s | %-30s | %-12s | %-8s | %-25s%n",
                "ID", "Service Name", "Category", "Mins", "Provider");
        System.out.println("--------------------------------------------------------------------------------");
        for (HealthService s : services) {
            System.out.printf("%-4d | %-30s | %-12s | %-8d | %-25s%n",
                    s.id(), s.serviceName(), s.category(), s.durationMinutes(), s.providerName());
        }
    }

    private void displayAppointments(List<Appointment> appts, String title) {
        System.out.println("\n======================================= " + title + " =======================================");
        if (appts.isEmpty()) {
            System.out.println("-> No appointments found.");
            return;
        }
        System.out.printf("%-4s | %-26s | %-10s | %-21s | %-10s | %-25s%n",
                "ID", "Service", "Date", "Time Slot", "Status", "Complaint / Remarks");
        System.out.println("--------------------------------------------------------------------------------------------------------------");
        for (Appointment a : appts) {
            String detail = a.chiefComplaint() + (a.staffRemarks().isBlank() ? "" : " | Note: " + a.staffRemarks());
            if (detail.length() > 25) {
                detail = detail.substring(0, 22) + "...";
            }
            System.out.printf("%-4d | %-26s | %-10s | %-21s | %-10s | %-25s%n",
                    a.id(), a.serviceName(), a.appointmentDate(), a.timeSlot(), a.status(), detail);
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

    private int readIntInRange(String prompt, int min, int max) {
        while (true) {
            int val = readIntInput(prompt);
            if (val >= min && val <= max) {
                return val;
            }
            System.out.println("-> [ERROR] Please enter a number between " + min + " and " + max + ".");
        }
    }
}