package com.triptune.chat.event;

import com.triptune.chat.repository.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChatDeleteEventListener {

    private final ChatMessageRepository chatMessageRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(ChatDeleteEvent event){
        try {
            chatMessageRepository.deleteAllByScheduleIdIn(event.scheduleIds());
        } catch (Exception e) {
            log.error("채팅 메시지 삭제 실패 : scheduleIds = {}", event.scheduleIds(), e);
        }
    }
}
