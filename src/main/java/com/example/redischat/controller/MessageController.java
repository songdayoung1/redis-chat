package com.example.redischat.controller;

import com.example.redischat.dto.BulkPerfTestRequest;
import com.example.redischat.dto.BulkSendRequest;
import com.example.redischat.dto.ChatMessagesResponse;
import com.example.redischat.dto.SendMessageRequest;
import com.example.redischat.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;


import java.util.List;
import java.util.stream.IntStream;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/chat")
public class MessageController {

    private final MessageService messageService;

    @PostMapping("/send")
    public String sendMessage(@RequestBody SendMessageRequest req) {

        log.info(">>> request roomId='{}', userId='{}', message='{}'",
                req.roomId(), req.userId(), req.message());

        messageService.saveMessage(req.roomId(), req.message(), req.userId());
        return "OK";
    }


    @GetMapping("/messages")
    public ChatMessagesResponse getMessages(
            @RequestParam String roomId,
            @RequestParam String userId,
            @RequestParam(defaultValue = "20") int limit
    ) {
        return messageService.getMessagesAndResetUnread(roomId, userId, limit);
    }


    @PostMapping("/bulk-send")
    public String bulkSend(@RequestBody BulkSendRequest req) {
        messageService.saveMessagesWithPipeline(req.roomId(), req.userId(), req.messages());
        return "OK";
    }

    /**
     * 1) 일반 방식: 루프 돌면서 saveMessage N번 호출
     * 예: POST /chat/bulk-test/normal (JSON Body)
     */
    @PostMapping("/bulk-test/normal")
    public String bulkTestNormal(@RequestBody BulkPerfTestRequest req) {

        int count = req.count() <= 0 ? 10000 : req.count(); // body에 count 안 넣으면 기본 10000으로

        // 테스트용 더미 메시지 생성
        List<String> messages = IntStream.range(0, count)
                .mapToObj(i -> "normal-msg-" + i)
                .toList();

        long start = System.currentTimeMillis();

        // ⬇⬇ 여기서 count(예: 1000) 만큼 Redis 호출
        for (String msg : messages) {
            messageService.saveMessage(req.roomId(), msg, req.userId());
        }

        long took = System.currentTimeMillis() - start;
        log.info("[NORMAL] roomId={}, userId={}, count={}, took={}ms",
                req.roomId(), req.userId(), count, took);

        return "[NORMAL] count=" + count + ", took=" + took + "ms";
    }

    /**
     * 2) Pipeline 방식: 한 번에 몰아서 보내는 버전
     * 예: POST /chat/bulk-test/pipeline (JSON Body)
     */
    @PostMapping("/bulk-test/pipeline")
    public String bulkTestPipeline(@RequestBody BulkPerfTestRequest req) {

        int count = req.count() <= 0 ? 10000 : req.count();

        List<String> messages = IntStream.range(0, count)
                .mapToObj(i -> "pipe-msg-" + i)
                .toList();

        long start = System.currentTimeMillis();

        // ⬇⬇ 이건 count 개를 pipeline으로 한 번에 보냄
        messageService.saveMessagesWithPipeline(req.roomId(), req.userId(), messages);

        long took = System.currentTimeMillis() - start;
        log.info("[PIPELINE] roomId={}, userId={}, count={}, took={}ms",
                req.roomId(), req.userId(), count, took);

        return "[PIPELINE] count=" + count + ", took=" + took + "ms";
    }

}
