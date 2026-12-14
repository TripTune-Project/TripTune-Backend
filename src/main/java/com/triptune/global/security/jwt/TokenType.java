package com.triptune.global.security.jwt;

import lombok.Getter;

@Getter
public enum TokenType {
    ACCESS("access"),
    REFRESH("refresh"),
    PASSWORD("password");

    private final String value;

    TokenType(String value) {
        this.value = value;
    }

    public boolean isMatchType(String tokenType){
        return this.value.equals(tokenType);
    }
}
