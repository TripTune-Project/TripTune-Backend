package com.triptune.member.enums;

public enum DeactivateValue {
    DEACTIVATE;

    public String generate(Long id){
        return name() + "_" + id;
    }
}
