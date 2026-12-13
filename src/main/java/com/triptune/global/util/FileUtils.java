package com.triptune.global.util;

import com.amazonaws.services.s3.model.ObjectMetadata;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.FileBadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
public class FileUtils {

    private static final Tika tika = new Tika();

    private static final Map<String, Set<String>> MIME_TO_EXT = Map.of(
            "image/jpeg", Set.of("jpg", "jpeg"),
            "image/png", Set.of("png")
    );
    private static final Map<String, String> MIME_TO_SAVE_EXT = Map.of(
            "image/jpeg", "jpeg",
            "image/png", "png"
    );

    public static String detectExtension(MultipartFile file){

        String mimeType = detectMimeType(file);
        Set<String> allowed = MIME_TO_EXT.get(mimeType);

        if(allowed == null){
            throw new FileBadRequestException(ErrorCode.INVALID_EXTENSION);
        }

        String originalExt = getExtension(file.getOriginalFilename()).toLowerCase();
        if (!allowed.contains(originalExt)){
            throw new FileBadRequestException(ErrorCode.INVALID_EXTENSION);
        }

        return MIME_TO_SAVE_EXT.get(mimeType);

    }


    public static String detectMimeType(MultipartFile file) {
        try (InputStream is = file.getInputStream()) {
            return tika.detect(is);
        } catch (IOException e) {
            log.error("파일 MIME 타입 검사 중 오류 발생", e);
            throw new FileBadRequestException(ErrorCode.INVALID_EXTENSION);
        }
    }

    public static String getExtension(String fileName){
        if (fileName == null || fileName.isEmpty()) {
            log.error("파일 확장자 추출 실패");
            throw new FileBadRequestException(ErrorCode.INVALID_EXTENSION);
        }

        int dotIndex = fileName.lastIndexOf(".");

        if(dotIndex > 0 && dotIndex < fileName.length() - 1){
            return fileName.substring(dotIndex + 1);
        } else {
            throw new FileBadRequestException(ErrorCode.INVALID_EXTENSION);
        }
    }


    public static ObjectMetadata generateMetadata(MultipartFile uploadFile){
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(uploadFile.getSize());
        metadata.setContentType(uploadFile.getContentType());

        return metadata;
    }
}
