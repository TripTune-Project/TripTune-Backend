package com.triptune.profile.service;

import com.triptune.global.s3.S3ObjectManager;
import com.triptune.global.s3.event.S3DeleteEvent;
import com.triptune.member.entity.Member;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.repository.ProfileImageRepository;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.exception.FileBadRequestException;
import com.triptune.profile.properties.DefaultProfileImageProperties;
import com.triptune.global.s3.S3Service;
import com.triptune.global.util.FileUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ProfileImageService {

    private static final String FILE_TAG = "profileImage";
    private static final String PROFILE_DIR = "img/profile";

    private final DefaultProfileImageProperties profileImageProperties;
    private final ProfileImageRepository profileImageRepository;
    private final S3Service s3Service;
    private final S3ObjectManager s3ObjectManager;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ProfileImage saveDefaultProfileImage() {
        ProfileImage profileImage = ProfileImage.createProfileImage(
                profileImageProperties.s3ObjectKey(),
                profileImageProperties.originalName(),
                profileImageProperties.fileName(),
                profileImageProperties.extension(),
                profileImageProperties.size()
        );

        return profileImageRepository.save(profileImage);
    }

    @Transactional
    public void updateProfileImage(Long memberId, MultipartFile profileImageFile) {
        validateFileExtension(profileImageFile);

        ProfileImage profileImage = getProfileImage(memberId);
        String oldS3ObjectKey = profileImage.getS3ObjectKey();

        String extension = FileUtils.getExtension(profileImageFile.getOriginalFilename());
        String savedFileName = s3ObjectManager.generateS3FileName(FILE_TAG, extension);
        String s3ObjectKey = s3ObjectManager.generateS3ObjectKey(PROFILE_DIR, savedFileName);

        s3Service.uploadToS3(profileImageFile, s3ObjectKey);
        profileImage.updateProfileImage(profileImageFile, s3ObjectKey, savedFileName, extension);

        if (!isDefaultProfileImage(oldS3ObjectKey)){
            eventPublisher.publishEvent(new S3DeleteEvent(oldS3ObjectKey));
        }

    }

    private void validateFileExtension(MultipartFile profileImageFile){
        if(!FileUtils.isValidExtension(profileImageFile)){
            throw new FileBadRequestException(ErrorCode.INVALID_EXTENSION);
        }
    }

    private ProfileImage getProfileImage(Long memberId){
        return profileImageRepository.findByMemberId(memberId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.PROFILE_IMAGE_NOT_FOUND));
    }

    @Transactional
    public void changeDefaultProfileImage(Member member) {
        ProfileImage profileImage = member.getProfileImage();
        String oldS3ObjectKey = profileImage.getS3ObjectKey();

        profileImage.updateDefaultProfileImage(profileImageProperties);

        if (!isDefaultProfileImage(oldS3ObjectKey)){
            eventPublisher.publishEvent(new S3DeleteEvent(oldS3ObjectKey));
        }
    }


    private boolean isDefaultProfileImage(String s3ObjectKey){
        return profileImageProperties.s3ObjectKey().equals(s3ObjectKey);
    }

}
