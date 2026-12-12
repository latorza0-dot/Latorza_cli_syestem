package com.scc.ui;

import com.scc.dao.ActivityLogDao;
import com.scc.dao.DatabaseInitializer;
import com.scc.dao.HealthcareDao;
import com.scc.dao.Userdao;
import com.scc.model.user;

import java.util.Scanner;

public class HealthcareSystemRunner {

    public static void main(String[] args) {
        DatabaseInitializer.initializer();
        new HealthcareDao().ensureTablesAndSeedData();

        Scanner scanner = new Scanner(System.in);
        Userdao userDao = new Userdao();
        ActivityLogDao logDao = new ActivityLogDao();

        while (true) {
            System.out.println("\n==========================================");
            System.out.println("  BRGY. HEALTHCARE APPOINTMENT SYSTEM");
            System.out.println("==========================================");
            System.out.println("1. Login");
            System.out.println("2. Register Account");
            System.out.println("3. Exit");
            System.out.print("Choose an option: ");

            String choice = scanner.nextLine().trim();
            switch (choice) {
                case "1" -> {
                    System.out.print("Enter username: ");
                    String username = scanner.nextLine().trim();
                    System.out.print("Enter password: ");
                    String password = scanner.nextLine().trim();

                    user loggedIn = userDao.login(username, password);
                    if (loggedIn != null) {
                        logDao.logAction(loggedIn.id(), "USER_LOGIN",
                                "User " + loggedIn.username() + " (ID: " + loggedIn.id() + ") logged in.");
                        switch (loggedIn.roles().toUpperCase()) {
                            case "ADMIN", "ADMINISTRATOR" ->
                                    new AccountManageMenu(userDao, scanner).display(loggedIn);
                            case "STAFF", "DOCTOR" ->
                                    new HealthcareStaffMenu(scanner).display(loggedIn);
                            case "USER", "PATIENT" ->
                                    new PatientAppointmentMenu(scanner).display(loggedIn);
                            default ->
                                    System.out.println("-> No portal configured for role: " + loggedIn.roles());
                        }
                    }
                }
                case "2" -> {
                    System.out.print("Enter new username: ");
                    String newUser = scanner.nextLine().trim();
                    System.out.print("Enter password: ");
                    String newPass = scanner.nextLine().trim();
                    System.out.print("Select role [1] Patient/User [2] Staff [3] Admin: ");
                    String roleChoice = scanner.nextLine().trim();
                    String role = switch (roleChoice) {
                        case "1" -> "USER";
                        case "2" -> "STAFF";
                        case "3" -> "ADMIN";
                        default -> null;
                    };
                    if (role == null) {
                        System.out.println("-> [ERROR] Invalid role choice.");
                    } else if (userDao.registerUser(newUser, newPass, role)) {
                        System.out.println("-> Registration submitted! Wait for Admin approval before logging in.");
                    }
                }
                case "3" -> {
                    System.out.println("Exiting Barangay Healthcare Appointment System. Goodbye!");
                    scanner.close();
                    return;
                }
                default -> System.out.println("-> [ERROR] Invalid option.");
            }
        }
    }
}