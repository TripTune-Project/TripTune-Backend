package com.triptune.member.repository;

import com.querydsl.jpa.impl.JPAQueryFactory;
import com.triptune.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

import static com.triptune.member.entity.QMember.member;
import static com.triptune.profile.entity.QProfileImage.profileImage;

@Repository
@RequiredArgsConstructor
public class MemberRepositoryCustomImpl implements MemberRepositoryCustom {
    private final JPAQueryFactory jpaQueryFactory;


    @Override
    public List<Member> findByIdsWithProfileImage(Set<Long> memberIds) {
        return jpaQueryFactory
                .selectFrom(member)
                .join(member.profileImage, profileImage)
                .where(member.memberId.in(memberIds))
                .fetchJoin()
                .fetch();
    }

}
