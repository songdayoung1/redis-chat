package com.example.redischat.dto;

import java.util.List;

public record ChatMessagesResponse(
        List<String> messages,
        long unreadBeforeReset
) {}
