package com.example.redischat.service;

import com.example.redischat.dto.ChatMessagesResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.stereotype.Service;

import java.util.List;


@Service
@RequiredArgsConstructor
@Slf4j
public class MessageService {

    private final RedisTemplate<String, Object> redisTemplate;


    /**
     * 1) 메시지 저장
     * 2) unread 증가
     * 를 하나의 원자적인 연산으로 처리
     */
    public void saveMessage(String roomId, String message, String userId) {
        String messageKey = "chat:" + roomId + ":messages";
        String unreadKey  = "chat:" + roomId + ":unread:" + userId;

        List<Object> txResult = redisTemplate.execute(new SessionCallback<List<Object>>() {
            @Override
            @SuppressWarnings("unchecked")
            public List<Object> execute(RedisOperations operations) throws DataAccessException {
                operations.multi(); // MULTI 시작

                operations.opsForList().leftPush(messageKey, message);
                operations.opsForValue().increment(unreadKey);

                // EXEC 실행, 각 명령의 결과가 리스트로 반환됨
                return operations.exec();
            }
        });

        log.info("TX Saved message. roomId={}, userId={}, txResult={}",
                roomId, userId, txResult);
    }

    /**
     * 한 번에 여러 메시지를 넣을 때 RTT(왕복 네트워크 비용)를 줄이기
     */
    public void saveMessagesWithPipeline(String roomId, String userId, List<String> messages) {
        String messageKey = "chat:" + roomId + ":messages";
        String unreadKey  = "chat:" + roomId + ":unread:" + userId;

        List<Object> results = redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(RedisOperations operations) throws DataAccessException {
                for (String msg : messages) {
                    operations.opsForList().leftPush(messageKey, msg);
                }
                // unread를 messages.size() 만큼 한 번에 올림
                operations.opsForValue().increment(unreadKey, messages.size());
                return null; // pipelined에선 리턴 값은 의미없음
            }
        });

        log.info("Pipeline saved {} messages. resultsSize={}", messages.size(), results.size());
    }


//    public void saveMessage(String roomId, String message, String userId) {
//        String messageKey = "chat:" + roomId + ":messages";
//        String unreadKey  = "chat:" + roomId + ":unread:" + userId;
//
//        Long listSize    = redisTemplate.opsForList().leftPush(messageKey, message);
//        Long unreadCount = redisTemplate.opsForValue().increment(unreadKey);
//
//        log.info("Saved message. roomId={}, userId={}, listSize={}, unreadCount={}",
//                roomId, userId, listSize, unreadCount);
//
//        log.info("Saved message. roomId={}, userId={} ",
//                roomId, unreadKey);
//    }

    public ChatMessagesResponse getMessagesAndResetUnread(String roomId, String userId, int limit) {
        String messageKey = "chat:" + roomId + ":messages";
        String unreadKey  = "chat:" + roomId + ":unread:" + userId;


        var rawList = redisTemplate.opsForList().range(messageKey, 0, limit - 1);

        List<String> messages = (rawList == null)
                ? List.of()
                : rawList.stream()
                .map(String::valueOf)
                .toList();

        Object unreadObj = redisTemplate.opsForValue().get(unreadKey);
        long unreadBefore = 0L;
        if (unreadObj != null) {
            unreadBefore = Long.parseLong(unreadObj.toString());
        }

        redisTemplate.opsForValue().set(unreadKey, "0");

        return new ChatMessagesResponse(messages, unreadBefore);
    }
}
