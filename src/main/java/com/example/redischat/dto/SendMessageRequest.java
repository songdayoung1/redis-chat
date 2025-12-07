package com.example.redischat.dto;

public record SendMessageRequest(
        String roomId,
        String userId,
        String message
) {}
