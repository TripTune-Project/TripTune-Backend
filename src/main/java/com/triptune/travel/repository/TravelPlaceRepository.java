package com.triptune.travel.repository;

import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.repository.dto.ThemePlaceRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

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


    @Query("""
        SELECT p
        FROM TravelPlace p
        JOIN FETCH p.contentType
        JOIN FETCH p.country
        JOIN FETCH p.city
        JOIN FETCH p.district
        LEFT JOIN FETCH p.travelImages
        WHERE p.placeId = :placeId
    """)
    Optional<TravelPlace> findDetailById(@Param("placeId") Long placeId);

    @Query(value = """
        SELECT t.place_id AS placeId,
               t.address AS address,
               t.detail_address AS detailAddress,
               t.place_name AS placeName,
               i.s3_object_key AS thumbnailS3ObjectKey
        FROM (
            SELECT p.place_id, p.address, p.detail_address, p.place_name, p.bookmark_cnt
            FROM travel_place p
            WHERE p.content_type_id = (SELECT content_type_id FROM content_type
                                       WHERE api_content_type_code = :apiContentTypeCode)
              AND p.bookmark_cnt BETWEEN 0 AND 50
              AND EXISTS (SELECT 1 FROM travel_image ti
                          WHERE ti.place_id = p.place_id AND ti.is_thumbnail = true)
            ORDER BY p.bookmark_cnt DESC, p.place_id
            LIMIT 20
        ) t
        JOIN travel_image i ON i.place_id = t.place_id AND i.is_thumbnail = true
        ORDER BY t.bookmark_cnt DESC, t.place_id
    """, nativeQuery = true)
    List<ThemePlaceRow> findRecommendTravelPlacesByTheme(@Param("apiContentTypeCode") int apiContentTypeCode);


}
