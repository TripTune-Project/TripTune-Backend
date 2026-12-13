package com.triptune.global.s3.event;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class S3DeleteEvent {
    private String s3ObjectKey;

    public S3DeleteEvent(String s3ObjectKey) {
        this.s3ObjectKey = s3ObjectKey;
    }
}
