package com.triptune.global.s3.event;

import com.amazonaws.services.s3.AmazonS3Client;
import com.triptune.global.exception.FileDeleteException;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.s3.S3Properties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class S3DeleteEventListener {

    private final AmazonS3Client amazonS3Client;
    private final S3Properties s3Properties;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(S3DeleteEvent s3DeleteEvent){
        String s3ObjectKey = s3DeleteEvent.s3ObjectKey();

        try{
            amazonS3Client.deleteObject(s3Properties.bucket(), s3ObjectKey);
            log.info("S3 이미지 삭제 성공 : s3ObjectKey = {}", s3ObjectKey);
        } catch(Exception e){
            log.error("S3 이미지 삭제 실패 : s3ObjectKey = {}", s3ObjectKey, e);
        }
    }
}