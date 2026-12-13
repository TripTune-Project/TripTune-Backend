package com.triptune.global.util;

import com.amazonaws.services.s3.model.ObjectMetadata;
import com.triptune.global.exception.FileBadRequestException;
import com.triptune.global.message.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockMultipartFile;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileUtilsTest {

    private static final byte[] PNG = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };
    private static final byte[] JPEG = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0
    };


    @ParameterizedTest
    @CsvSource({"test.jpg", "/test.jpg", "/test/image.jpg"})
    @DisplayName("파일 확장자 추출")
    void getExtension(String fileName){
        // given, when
        String response = FileUtils.getExtension(fileName);

        // then
        assertThat(response).isEqualTo("jpg");
    }

    @ParameterizedTest
    @CsvSource({".jpg", "/test.", "./testjpg"})
    @DisplayName("파일 확장자 추출 실패로 예외 발생")
    void getExtensionException(String fileName){
        // given, when
        FileBadRequestException fail = assertThrows(FileBadRequestException.class,
                () -> FileUtils.getExtension(fileName));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INVALID_EXTENSION);
    }

    @ParameterizedTest
    @MethodSource("createCorrectMultipartFiles")
    @DisplayName("파일 확장자 검사 후 추출")
    void detectExtension(MockMultipartFile file){
        // given, when
        String extension = FileUtils.detectExtension(file);

        // then
         assertThat(extension).isIn("jpeg", "png");
    }

    @ParameterizedTest
    @MethodSource("createInCorrectMultipartFiles")
    @DisplayName("파일 확장자 검사 후 추출 실패로 예외 발생")
    void detectExtension_exception(MockMultipartFile file){
        // given, when
        FileBadRequestException fail = assertThrows(FileBadRequestException.class,
                () -> FileUtils.detectExtension(file));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INVALID_EXTENSION);
    }

    @ParameterizedTest
    @MethodSource("createCorrectMultipartFiles")
    @DisplayName("파일 메타데이터 생성")
    void generateMetadata(MockMultipartFile file){
        // given, when
        ObjectMetadata response = FileUtils.generateMetadata(file);

        // then
        assertThat(response).isNotNull();
        assertThat(response.getContentLength()).isEqualTo(file.getSize());
    }


    static Stream<Arguments> createCorrectMultipartFiles() {
        return Stream.of(
                Arguments.of(new MockMultipartFile("file2", "test2.jpeg", "image/jpeg", JPEG)),
                Arguments.of(new MockMultipartFile("file3", "test3.png", "image/png", PNG))
        );
    }


    static Stream<Arguments> createInCorrectMultipartFiles(){
        return Stream.of(
                Arguments.of(new MockMultipartFile("file1", "test1.gif", "image/jpg", JPEG)),
                Arguments.of(new MockMultipartFile("file2", "test2.jpeg.exe", "image/jpeg", JPEG)),
                Arguments.of(new MockMultipartFile("file3", "test3.png.jpg.exe", "image/png", PNG))
        );
    }

}