package com.triptune.member.repository;

import com.triptune.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long>, MemberRepositoryCustom {
    boolean existsByNickname(String nickname);
    boolean existsByEmail(String email);
    Optional<Member> findByEmail(String email);
    Optional<Member> findByNickname(String nickname);

    @Query("""
        SELECT m
        FROM Member m
        JOIN FETCH m.profileImage
        WHERE m.email = :email
    """)
    Optional<Member> findByEmailWithProfileImage(@Param("email") String email);

    @Query("""
        SELECT m
        FROM Member m
        LEFT JOIN FETCH m.socialMembers
        JOIN FETCH m.profileImage
        WHERE m.id = :memberId
    """)
    Optional<Member> findByIdWithSocialMembersAndProfileImage(@Param("memberId") Long memberId);

    @Query("SELECT m.memberId FROM Member m WHERE m.email = :email")
    Optional<Long> findMemberIdByEmail(@Param("email") String email);

    @Query("SELECT m FROM Member m JOIN FETCH m.profileImage WHERE m.id = :memberId")
    Optional<Member> findByIdWithProfileImage(@Param("memberId") Long memberId);
}
