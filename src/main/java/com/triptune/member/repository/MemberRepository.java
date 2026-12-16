package com.triptune.member.repository;

import com.triptune.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long>, MemberRepositoryCustom {
    boolean existsByNickname(@Param("nickname") String nickname);
    boolean existsByEmail(@Param("email") String email);
    Optional<Member> findByEmail(@Param("email") String email);
    Optional<Member> findByNickname(@Param("nickname") String nickname);

    @Query("""
        select m
        from Member m 
        left join fetch m.socialMembers 
        join fetch m.profileImage
        where m.id = :memberId
    """)
    Optional<Member> findByIdWithSocialMembersAndProfileImage(@Param("memberId") Long memberId);

    @Query("select m.memberId from Member m where m.email = :email")
    Optional<Long> findMemberIdByEmail(@Param("email") String email);

    @Query("select m from Member m join fetch m.profileImage where m.id = :memberId")
    Optional<Member> findByIdWithProfileImage(@Param("memberId") Long memberId);
}
