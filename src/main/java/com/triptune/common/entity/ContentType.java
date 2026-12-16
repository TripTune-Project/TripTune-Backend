package com.triptune.common.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContentType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "content_type_id")
    private Long contentTypeId;

    @Column(name = "content_type_name")
    private String contentTypeName;

    @Column(name = "api_content_type_code")
    private Integer apiContentTypeCode;


    private ContentType(String contentTypeName, Integer apiContentTypeCode) {
        this.contentTypeName = contentTypeName;
        this.apiContentTypeCode = apiContentTypeCode;
    }

    public static ContentType createContentType(String contentTypeName, Integer apiContentTypeCode) {
        return new ContentType(contentTypeName, apiContentTypeCode);
    }


}
