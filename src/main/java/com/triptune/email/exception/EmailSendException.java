package com.triptune.email.exception;

import com.triptune.global.exception.BusinessException;
import com.triptune.global.message.ErrorCode;

public class EmailSendException extends BusinessException {
    public EmailSendException(ErrorCode errorCode){
        super(errorCode);
    }
}
