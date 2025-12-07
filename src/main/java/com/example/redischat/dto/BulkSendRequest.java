// dto/BulkSendRequest.java
package com.example.redischat.dto;

import java.util.List;

public record BulkSendRequest(
        String roomId,
        String userId,
        List<String> messages
) {}
