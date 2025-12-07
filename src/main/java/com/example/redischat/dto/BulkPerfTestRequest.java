package com.example.redischat.dto;

public record BulkPerfTestRequest(
        String roomId,
        String userId,
        int count
) {}
