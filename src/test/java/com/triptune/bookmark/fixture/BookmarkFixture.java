package com.triptune.bookmark.fixture;

import com.triptune.bookmark.dto.request.BookmarkCreateRequest;
import com.triptune.bookmark.entity.Bookmark;
import com.triptune.bookmark.repository.dto.PlaceBookmarkQueryDto;
import com.triptune.member.entity.Member;
import com.triptune.travel.entity.TravelPlace;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

public class BookmarkFixture {

    public static Bookmark createBookmark(Member member, TravelPlace travelPlace){
        return Bookmark.createBookmark(member, travelPlace);
    }

    public static Bookmark createBookmark(Member member, TravelPlace travelPlace, LocalDateTime createdAt){
        Bookmark bookmark = Bookmark.createBookmark(member, travelPlace);
        ReflectionTestUtils.setField(bookmark, "createdAt", createdAt);
        return bookmark;
    }

    public static BookmarkCreateRequest createBookmarkRequest(Long placeId){
        return BookmarkCreateRequest.builder()
                .placeId(placeId)
                .build();
    }

    public static PlaceBookmarkQueryDto createPlaceBookmarkQueryDto(TravelPlace place, String thumbnailS3ObjectKey) {
        return new PlaceBookmarkQueryDto(
                place.getPlaceId(),
                place.getCountry().getCountryName(),
                place.getCity().getCityName(),
                place.getDistrict().getDistrictName(),
                place.getAddress(),
                place.getDetailAddress(),
                place.getPlaceName(),
                thumbnailS3ObjectKey
        );
    }
}
