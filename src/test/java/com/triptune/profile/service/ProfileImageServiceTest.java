package com.triptune.profile.service;

import com.triptune.global.s3.S3ObjectManager;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.repository.ProfileImageRepository;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.exception.FileBadRequestException;
import com.triptune.profile.properties.DefaultProfileImageProperties;
import com.triptune.global.s3.S3Service;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProfileImageServiceTest {

    @InjectMocks private ProfileImageService profileImageService;
    @Mock private S3Service s3Service;
    @Mock private ProfileImageRepository profileImageRepository;
    @Mock private DefaultProfileImageProperties imageProperties;
    @Mock private S3ObjectManager s3ObjectManager;
    @Mock private ApplicationEventPublisher publisher;



    @Test
    @DisplayName("프로필 이미지 수정")
    void updateProfileImage() throws IOException {
        // given
        byte[] content = ProfileImageFixture.createByteTypeImage("jpeg");
        MockMultipartFile mockMultipartFile = new MockMultipartFile(
                "newFile",
                "newFileOriginalName.jpeg",
                "image/jpeg",
                content
        );

        ProfileImage profileImage = ProfileImageFixture.createProfileImage("memberImage");
        Member member = MemberFixture.createNativeTypeMember("member@email.com", profileImage);

        when(profileImageRepository.findByMemberId(any()))
                .thenReturn(Optional.of(profileImage));
        when(s3ObjectManager.generateS3FileName(anyString(), anyString()))
                .thenReturn(mockMultipartFile.getName());
        when(s3ObjectManager.generateS3ObjectKey(anyString(), anyString()))
                .thenReturn(profileImage.getS3ObjectKey());
        when(imageProperties.s3ObjectKey())
                .thenReturn("default/profile-image.jpeg");

        // when
        assertDoesNotThrow(() -> profileImageService.updateProfileImage(member.getMemberId(), mockMultipartFile));

        // then
        assertThat(profileImage.getFileName()).isEqualTo(mockMultipartFile.getName());
        assertThat(profileImage.getOriginalName()).isEqualTo(mockMultipartFile.getOriginalFilename());
        assertThat(profileImage.getFileSize()).isEqualTo(mockMultipartFile.getSize());
        assertThat(profileImage.getFileType()).isEqualTo("jpeg");
    }


    @Test
    @DisplayName("프로필 이미지 수정 시 허용되지 않은 확장자로 예외 발생")
    void updateProfileImage_invalidExtension() throws IOException {
        // given
        byte[] content = ProfileImageFixture.createByteTypeImage("gif");
        MockMultipartFile mockMultipartFile = new MockMultipartFile("newFile", "newFileOriginalName.gif", "image/gif", content);

        // when
        FileBadRequestException fail = assertThrows(FileBadRequestException.class,
                () -> profileImageService.updateProfileImage(1L, mockMultipartFile));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.INVALID_EXTENSION);
    }

    @Test
    @DisplayName("프로필 이미지 수정 시 이미지 데이터 찾을 수 없어 예외 발생")
    void updateProfileImage_profileImageNotFound() throws IOException {
        // given
        byte[] content = ProfileImageFixture.createByteTypeImage("png");
        MockMultipartFile mockMultipartFile = new MockMultipartFile("newFile", "newFileOriginalName.png", "image/png", content);

        when(profileImageRepository.findByMemberId(any())).thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> profileImageService.updateProfileImage(1L, mockMultipartFile));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.PROFILE_IMAGE_NOT_FOUND);
    }


}
