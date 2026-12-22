package com.triptune.travel.repository;

import com.triptune.travel.entity.TravelPlace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TravelPlaceRepository extends JpaRepository<TravelPlace, Long>, TravelPlaceRepositoryCustom {

    @Modifying
    @Query("""
        UPDATE TravelPlace p
        SET p.bookmarkCnt = p.bookmarkCnt + 1
        WHERE p.placeId = :placeId
    """)
    void increaseBookmarkCnt(@Param("placeId") Long placeId);

    @Modifying
    @Query("""
        UPDATE TravelPlace p
        SET p.bookmarkCnt = p.bookmarkCnt - 1
        WHERE p.placeId = :placeId
            AND p.bookmarkCnt > 0
    """)
    int decreaseBookmarkCnt(@Param("placeId") Long placeId);
}
