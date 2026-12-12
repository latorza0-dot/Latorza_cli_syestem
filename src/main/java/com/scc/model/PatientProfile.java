package com.scc.model;

public record PatientProfile(
        int id,
        int userId,
        String fullName,
        int age,
        String sex,
        String purokOrAddress,
        String contactNumber,
        String bloodType,
        String medicalNotes
) {}