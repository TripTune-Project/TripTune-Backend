package com.triptune.bookmark.repository;

import com.triptune.bookmark.entity.Bookmark;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;

@Repository
public interface BookmarkRepository extends JpaRepository<Bookmark, Long>, BookmarkRepositoryCustom {
    boolean existsByMember_MemberIdAndTravelPlace_PlaceId(Long memberId, Long placeId);

    @Modifying
    @Query("DELETE FROM Bookmark b WHERE b.member.memberId = :memberId AND b.travelPlace.placeId = :placeId")
    int deleteByMemberIdAndPlaceId(@Param("memberId") Long memberId, @Param("placeId") Long placeId);

    @Modifying
    @Query("DELETE FROM Bookmark b WHERE b.member.memberId = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);


    @Query("""
        SELECT b.travelPlace.placeId
        FROM Bookmark b
        WHERE b.member.memberId = :memberId
            AND b.travelPlace.placeId in :placeIds
    """)
    Set<Long> findBookmarkedPlaceIds(@Param("memberId") Long memberId, @Param("placeIds") Set<Long> placeIds);
}
