package com.triptune.common.fixture;

import com.triptune.common.entity.ContentType;
import com.triptune.travel.enums.ThemeType;

public class ContentTypeFixture {

    public static ContentType createContentType(ThemeType themeType){
        return ContentType.createContentType(
                themeType.getContentTypeName(),
                themeType.getApiContentTypeCode()
        );
    }
}
