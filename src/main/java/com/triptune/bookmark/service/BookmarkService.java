package com.triptune.bookmark.service;

import com.triptune.bookmark.dto.request.BookmarkCreateRequest;
import com.triptune.bookmark.entity.Bookmark;
import com.triptune.bookmark.repository.BookmarkRepository;
import com.triptune.global.exception.DataExistException;
import com.triptune.global.exception.DataNotFoundException;
import com.triptune.global.message.ErrorCode;
import com.triptune.member.entity.Member;
import com.triptune.member.repository.MemberRepository;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.repository.TravelPlaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class BookmarkService {

    private final MemberRepository memberRepository;
    private final TravelPlaceRepository travelPlaceRepository;
    private final BookmarkRepository bookmarkRepository;

    @Transactional
    public void createBookmark(Long memberId, BookmarkCreateRequest createRequest) {
        Member member = getMember(memberId);
        TravelPlace place = getPlace(createRequest.getPlaceId());

        try {
            Bookmark bookmark = Bookmark.createBookmark(member, place);
            bookmarkRepository.saveAndFlush(bookmark);
        } catch (DataIntegrityViolationException e){
            throw new DataExistException(ErrorCode.ALREADY_EXISTED_BOOKMARK);
        }

        travelPlaceRepository.increaseBookmarkCnt(place.getPlaceId());
    }


    private Member getMember(Long memberId){
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void deleteBookmark(Long memberId, Long placeId) {
        if (!isExistBookmark(memberId, placeId)){
            throw new DataNotFoundException(ErrorCode.BOOKMARK_NOT_FOUND);
        }

        bookmarkRepository.deleteByMemberIdAndPlaceId(memberId, placeId);

        int updated = travelPlaceRepository.decreaseBookmarkCnt(placeId);
        if (updated == 0){
            log.error("북마크 횟수 불일치 memberId={}, placeId={}", memberId, placeId);
        }
    }

    private TravelPlace getPlace(Long placeId){
        return travelPlaceRepository.findById(placeId)
                .orElseThrow(() -> new DataNotFoundException(ErrorCode.PLACE_NOT_FOUND));
    }


    private boolean isExistBookmark(Long memberId, Long placeId){
        return bookmarkRepository.existsByMember_MemberIdAndTravelPlace_PlaceId(memberId, placeId);
    }

}
