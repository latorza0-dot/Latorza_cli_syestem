package com.scc.model;

public record Appointment(
        int id,
        int patientUserId,
        String patientName,
        int serviceId,
        String serviceName,
        String appointmentDate,
        String timeSlot,
        String status,
        String chiefComplaint,
        String staffRemarks,
        String createdAt
) {}