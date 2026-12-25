package com.triptune.travel.enums;

import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.CustomIllegalArgumentException;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;

@Getter
@AllArgsConstructor
public enum ThemeType {
    ALL("all", null,  null),
    ATTRACTIONS("attractions", "관광지", 12),
    CULTURE("culture", "문화시설", 14),
    SPORTS("sports", "레포츠",28),
    LODGING("lodging", "숙박", 32),
    SHOPPING("shopping", "쇼핑", 38),
    FOOD("food", "음식점", 39);

    private final String value;
    private final String contentTypeName;
    private final Integer apiContentTypeCode;

    public static ThemeType from(String themeType){
        return Arrays.stream(ThemeType.values())
                .filter(theme -> theme.getValue().equals(themeType))
                .findFirst()
                .orElseThrow(() -> new CustomIllegalArgumentException(ErrorCode.ILLEGAL_THEME_TYPE));
    }


    public List<Integer> getApiContentTypeCodes() {
        return Arrays.stream(values())
                .filter(theme -> theme != ALL)
                .filter(theme -> this == ALL || theme == this)
                .map(ThemeType::getApiContentTypeCode)
                .toList();
    }

}
