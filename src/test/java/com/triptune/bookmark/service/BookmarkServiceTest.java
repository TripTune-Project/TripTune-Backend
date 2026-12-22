package com.triptune.bookmark.service;

import com.triptune.bookmark.entity.Bookmark;
import com.triptune.bookmark.fixture.BookmarkFixture;
import com.triptune.bookmark.dto.request.BookmarkCreateRequest;
import com.triptune.bookmark.repository.BookmarkRepository;
import com.triptune.common.entity.*;
import com.triptune.common.fixture.*;
import com.triptune.member.entity.Member;
import com.triptune.member.fixture.MemberFixture;
import com.triptune.member.repository.MemberRepository;
import com.triptune.profile.entity.ProfileImage;
import com.triptune.profile.fixture.ProfileImageFixture;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.enums.ThemeType;
import com.triptune.travel.fixture.TravelPlaceFixture;
import com.triptune.travel.repository.TravelPlaceRepository;
import com.triptune.global.message.ErrorCode;
import com.triptune.global.exception.DataExistException;
import com.triptune.global.exception.DataNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BookmarkServiceTest  {

    @InjectMocks private BookmarkService bookmarkService;
    @Mock private BookmarkRepository bookmarkRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private TravelPlaceRepository travelPlaceRepository;

    private Member member;
    private TravelPlace place1;
    private TravelPlace place2;

    @BeforeEach
    void setUp(){
        Country country = CountryFixture.createCountry();
        City city = CityFixture.createSeoul(country);
        District district = DistrictFixture.createDistrict(city, "강남구");
        ContentType contentType = ContentTypeFixture.createContentType(ThemeType.ATTRACTIONS);

        ProfileImage profileImage = ProfileImageFixture.createProfileImage("memberImage");
        member = MemberFixture.createNativeTypeMemberWithId(1L, "member@email.com", profileImage);
        place1 = TravelPlaceFixture.createTravelPlaceWithId(
                1L,
                country,
                city,
                district,
                contentType,
                "여행지1"
        );
        place2 = TravelPlaceFixture.createTravelPlaceWithId(
                2L,
                country,
                city,
                district,
                contentType,
                "여행지2"
        );

    }

    @Test
    @DisplayName("북마크 추가")
    void createBookmark(){
        // given
        BookmarkCreateRequest request = BookmarkFixture.createBookmarkRequest(place1.getPlaceId());

        when(memberRepository.findById(member.getMemberId()))
                .thenReturn(Optional.of(member));
        when(travelPlaceRepository.findById(place1.getPlaceId()))
                .thenReturn(Optional.of(place1));

        // when
        assertDoesNotThrow(() -> bookmarkService.createBookmark(member.getMemberId(), request));

        // then
        verify(bookmarkRepository).saveAndFlush(any(Bookmark.class));
    }

    @Test
    @DisplayName("북마크 추가 시 회원 데이터 없어 예외 발생")
    void createBookmark_memberNotFound(){
        // given
        BookmarkCreateRequest request = BookmarkFixture.createBookmarkRequest(place1.getPlaceId());

        when(memberRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> bookmarkService.createBookmark(1004L, request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("북마크 추가 시 여행지 데이터 없어 예외 발생")
    void createBookmark_placeNotFound(){
        // given
        BookmarkCreateRequest request = BookmarkFixture.createBookmarkRequest(1004L);

        when(memberRepository.findById(member.getMemberId()))
                .thenReturn(Optional.of(member));
        when(travelPlaceRepository.findById(1004L))
                .thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> bookmarkService.createBookmark(member.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.PLACE_NOT_FOUND);

    }

    @Test
    @DisplayName("북마크 추가 시 이미 북마크로 등록 되어 있어 예외 발생")
    void createBookmark_alreadyBookmarked(){
        // given
        BookmarkCreateRequest request = BookmarkFixture.createBookmarkRequest(place1.getPlaceId());

        when(memberRepository.findById(member.getMemberId()))
                .thenReturn(Optional.of(member));
        when(travelPlaceRepository.findById(place1.getPlaceId()))
                .thenReturn(Optional.of(place1));
        when(bookmarkRepository.saveAndFlush(any(Bookmark.class)))
                .thenThrow(DataIntegrityViolationException.class);

        // when
        DataExistException fail = assertThrows(DataExistException.class,
                () -> bookmarkService.createBookmark(member.getMemberId(), request));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.ALREADY_EXISTED_BOOKMARK);
    }



    @Test
    @DisplayName("북마크 삭제")
    void deleteBookmark(){
        // given
        int beforeBookmarkCnt = place2.getBookmarkCnt();

        when(bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(anyLong(), anyLong())).thenReturn(true);
        when(travelPlaceRepository.findById(anyLong())).thenReturn(Optional.of(place2));

        // when
        assertDoesNotThrow(() -> bookmarkService.deleteBookmark(1L, 2L));

        // then
        verify(bookmarkRepository).deleteByMemberIdAndPlaceId(anyLong(), anyLong());
        assertThat(place2.getBookmarkCnt()).isEqualTo(beforeBookmarkCnt-1);
    }

    @Test
    @DisplayName("북마크 삭제 시 북마크 데이터가 존재하지 않아 예외 발생")
    void deleteBookmark_bookmarkNotFound(){
        // given
        when(bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(anyLong(), anyLong())).thenReturn(false);

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> bookmarkService.deleteBookmark(1L, 1L));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.BOOKMARK_NOT_FOUND);

    }

    @Test
    @DisplayName("북마크 삭제 시 여행지 데이터가 존재하지 않아 예외 발생")
    void deleteBookmark_placeNotFound(){
        // given
        when(bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(anyLong(), anyLong())).thenReturn(true);
        when(travelPlaceRepository.findById(anyLong())).thenReturn(Optional.empty());

        // when
        DataNotFoundException fail = assertThrows(DataNotFoundException.class,
                () -> bookmarkService.deleteBookmark(1L, 1000L));

        // then
        assertThat(fail.getErrorCode()).isEqualTo(ErrorCode.PLACE_NOT_FOUND);

    }

}