package com.triptune.profile.repository;

import com.triptune.profile.entity.ProfileImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProfileImageRepository extends JpaRepository<ProfileImage, Long> {
    @Query("SELECT m.profileImage FROM Member m WHERE m.memberId = :memberId")
    Optional<ProfileImage> findByMemberId(@Param("memberId") Long memberId);

    @Query("SELECT m.profileImage.s3ObjectKey FROM Member m WHERE m.memberId = :memberId")
    String findS3ObjectKeyByMemberId(@Param("memberId") Long memberId);
}

