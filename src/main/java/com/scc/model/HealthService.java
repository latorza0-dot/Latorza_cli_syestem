package com.scc.model;

public record HealthService(
        int id,
        String serviceName,
        String category,
        int durationMinutes,
        String providerName,
        boolean active
) {}