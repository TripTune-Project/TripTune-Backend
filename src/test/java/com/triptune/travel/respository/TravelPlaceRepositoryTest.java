package com.triptune.travel.respository;

import com.triptune.common.entity.*;
import com.triptune.common.fixture.*;
import com.triptune.common.repository.*;
import com.triptune.global.config.QuerydslConfig;
import com.triptune.global.util.PageUtils;
import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.entity.TravelImage;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.fixture.TravelImageFixture;
import com.triptune.travel.fixture.TravelPlaceFixture;
import com.triptune.travel.repository.TravelImageRepository;
import com.triptune.travel.repository.TravelPlaceRepository;
import com.triptune.travel.repository.dto.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;

import static com.triptune.travel.enums.ThemeType.*;
import static com.triptune.travel.enums.ThemeType.FOOD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

@DataJpaTest
@Import({QuerydslConfig.class})
@ActiveProfiles("h2")
public class TravelPlaceRepositoryTest {
    @Autowired private TravelPlaceRepository travelPlaceRepository;
    @Autowired private CityRepository cityRepository;
    @Autowired private CountryRepository countryRepository;
    @Autowired private DistrictRepository districtRepository;
    @Autowired private TravelImageRepository travelImageRepository;
    @Autowired private ContentTypeRepository contentTypeRepository;
    @Autowired private EntityManager em;

    private Country country;
    private City city;
    private District gangnam;
    private District junggu;
    private ContentType attractionContentType;
    private ContentType sportsContentType;


    @BeforeEach
    void setUp(){
        country = countryRepository.save(CountryFixture.createCountry());
        city = cityRepository.save(CityFixture.createSeoul(country));
        gangnam = districtRepository.save(DistrictFixture.createDistrict(city, "강남구"));
        junggu = districtRepository.save(DistrictFixture.createDistrict(city, "중구"));
        attractionContentType = contentTypeRepository.save(ContentTypeFixture.createContentType(ATTRACTIONS));
        sportsContentType = contentTypeRepository.save(ContentTypeFixture.createContentType(SPORTS));
    }


    @Test
    @DisplayName("여행지 목록 조회 - 사용자 위치 정보 포함")
    void findAllByLocation(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithLocation(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        37.5,
                        127.0281573537
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        TravelPlace jungguPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithLocation(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        37.477,
                        127.0
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);
        PlaceLocationRequest placeLocationRequest = TravelPlaceFixture.createTravelLocationRequest(37.497, 127.0);
        int radius = 5;   // 5km 이내

        // when
        Page<PlaceDistanceQueryDto> response = travelPlaceRepository.findAllByLocation(pageable, placeLocationRequest, radius);

        // then
        List<PlaceDistanceQueryDto> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceDistanceQueryDto::placeName,
                        PlaceDistanceQueryDto::thumbnailS3ObjectKey
                )
                .containsExactly(
                        tuple(jungguPlace.getPlaceName(), null),
                        tuple(gangnamPlace.getPlaceName(), gangnamThumb.getS3ObjectKey())
                );

        assertThat(content)
                .extracting(PlaceDistanceQueryDto::distance)
                .doesNotContainNull();
    }


    @Test
    @DisplayName("여행지 목록 조회 시 결과 없는 경우 - 사용자 위치 정보 포함")
    void findAllByLocation_emptyResult(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1"
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2"
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);
        PlaceLocationRequest placeLocationRequest = TravelPlaceFixture.createTravelLocationRequest(99.999999, 99.999999);
        int radius = 5;   // 5km 이내

        // when
        Page<PlaceDistanceQueryDto> response = travelPlaceRepository.findAllByLocation(pageable, placeLocationRequest, radius);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }


    @Test
    @DisplayName("여행지 목록 조회 - 사용자 위치 정보 미포함(중구)")
    void findAllByJungGu(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        0.1
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        TravelPlace jungguPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceBasicDistanceQueryDto> response = travelPlaceRepository.findAllByJungGu(pageable);

        // then
        List<PlaceBasicDistanceQueryDto> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(2);
        assertThat(content)
                .extracting(
                        PlaceBasicDistanceQueryDto::placeId,
                        PlaceBasicDistanceQueryDto::placeName,
                        PlaceBasicDistanceQueryDto::distance
                )
                .containsExactly(
                        tuple(jungguPlace.getPlaceId(), jungguPlace.getPlaceName(), 0.0),
                        tuple(gangnamPlace.getPlaceId(), gangnamPlace.getPlaceName(), 0.1)
                );
    }


    @Test
    @DisplayName("여행지 목록 조회 시 결과 없는 경우 - 사용자 위치 정보 미포함(중구)")
    void findAllByJungGu_emptyResult(){
        // given
        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceBasicDistanceQueryDto> response = travelPlaceRepository.findAllByJungGu(pageable);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }


    @Test
    @DisplayName("여행지 검색 - 사용자 위치 정보 포함")
    void searchAllByLocation(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithLocation(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        37.49,
                        127.0281573537
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithLocation(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        37.477,
                        127.0
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);
        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest(37.4970465429, 127.0281573537, "강남");

        // when
        Page<PlaceDistanceQueryDto> response = travelPlaceRepository.searchAllByLocation(pageable, request);

        // then
        List<PlaceDistanceQueryDto> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(1);
        assertThat(content.get(0).placeName()).isEqualTo(gangnamPlace.getPlaceName());
        assertThat(content.get(0).district()).isEqualTo(gangnamPlace.getDistrict().getDistrictName());
        assertThat(content.get(0).distance()).isNotNull();
        assertThat(content.get(0).thumbnailS3ObjectKey()).isEqualTo(gangnamThumb.getS3ObjectKey());
    }


    @Test
    @DisplayName("여행지 검색 시 결과 없는 경우 - 사용자 위치 정보 포함")
    void searchAllByLocation_emptyResult(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithLocation(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        37.49,
                        127.0281573537
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithLocation(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        37.477,
                        127.0
                )
        );
        Pageable pageable = PageUtils.defaultPageable(1);
        PlaceSearchRequest request = TravelPlaceFixture.createTravelSearchRequest(37.4970465429, 127.0281573537, "ㅁㄴㅇㄹ");

        // when
        Page<PlaceDistanceQueryDto> response = travelPlaceRepository.searchAllByLocation(pageable, request);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }



    @Test
    @DisplayName("여행지 검색 - 사용자 위치 정보 미포함(중구)")
    void searchAllByJungGu(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        0.1
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceDistanceQueryDto> response = travelPlaceRepository.searchAllByJungGu(pageable, "강남");

        // then
        List<PlaceDistanceQueryDto> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(1);
        assertThat(content.get(0).placeName()).isEqualTo(gangnamPlace.getPlaceName());
        assertThat(content.get(0).district()).isEqualTo(gangnamPlace.getDistrict().getDistrictName());
        assertThat(content.get(0).distance()).isEqualTo(0.1);
        assertThat(content.get(0).thumbnailS3ObjectKey()).isEqualTo(gangnamThumb.getS3ObjectKey());
    }


    @Test
    @DisplayName("여행지 검색 시 결과 존재하지 않는 경우 - 사용자 위치 정보 미포함(중구)")
    void searchAllByJungGu_emptyResult(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        0.1
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );
        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceDistanceQueryDto> response = travelPlaceRepository.searchAllByJungGu(pageable, "ㅁㄴㅇㄹ");

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }



    @Test
    @DisplayName("거리 정보 없는 여행지 검색")
    void searchAllWithoutDistance(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1"
                )
        );
        TravelImage gangnamThumbnail = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2"
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);

        String keyword = "강남";

        // when
        Page<PlaceQueryDto> response = travelPlaceRepository.searchAllWithoutDistance(pageable, keyword);

        // then
        List<PlaceQueryDto> content = response.getContent();
        assertThat(response.getTotalElements()).isEqualTo(1);
        assertThat(content.get(0).district()).contains(keyword);
        assertThat(content.get(0).placeName()).isEqualTo(gangnamPlace.getPlaceName());
        assertThat(content.get(0).thumbnailS3ObjectKey()).isEqualTo(gangnamThumbnail.getS3ObjectKey());
    }

    @Test
    @DisplayName("거리 정보 없는 여행지 검색 시 결과 없는 경우")
    void searchAllWithoutDistance_emptyResult(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1"
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2"
                )
        );

        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceQueryDto> response = travelPlaceRepository.searchAllWithoutDistance(pageable, "ㅁㄴㅇㄹ");

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }


    @Test
    @DisplayName("거리 정보 없는 여행지 목록 조회 - 사용자 위치 정보 미포함(중구)")
    void findAllByJungGuWithoutDistance(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        0.1
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        TravelPlace jungguPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );

        City busan = cityRepository.save(CityFixture.createBusan(country));
        District busanDistrict = districtRepository.save(DistrictFixture.createDistrict(busan, "금정구"));
        TravelPlace busanPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        busan,
                        busanDistrict,
                        attractionContentType,
                        "부산 여행지",
                        100000
                )
        );
        TravelImage busanThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지2", false));

        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceBasicQueryDto> response = travelPlaceRepository.findAllByJungGuWithoutDistance(pageable);

        // then
        assertThat(response.getTotalElements()).isEqualTo(3);
        assertThat(response.getContent())
                .extracting(PlaceBasicQueryDto::placeId, PlaceBasicQueryDto::placeName, PlaceBasicQueryDto::address)
                .containsExactly(
                        tuple(jungguPlace.getPlaceId(), jungguPlace.getPlaceName(), jungguPlace.getAddress()),
                        tuple(gangnamPlace.getPlaceId(), gangnamPlace.getPlaceName(), gangnamPlace.getAddress()),
                        tuple(busanPlace.getPlaceId(), busanPlace.getPlaceName(), busanPlace.getAddress())
                );

    }


    @Test
    @DisplayName("거리 정보 없는 여행지 목록 조회 시 결과 없는 경우 - 사용자 위치 정보 미포함(중구)")
    void findAllByJungGuWithoutDistance_emptyResult(){
        // given
        Pageable pageable = PageUtils.defaultPageable(1);

        // when
        Page<PlaceBasicQueryDto> response = travelPlaceRepository.findAllByJungGuWithoutDistance(pageable);

        // then
        assertThat(response.getTotalElements()).isEqualTo(0);
        assertThat(response.getContent()).isEmpty();
    }

    @Test
    @DisplayName("placeId 로 country, city, district, 썸네일 이미지 조회")
    void findAllByIdsWithLocationAndThumbnail() {
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        0.1
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        TravelPlace jungguPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );

        City busan = cityRepository.save(CityFixture.createBusan(country));
        District busanDistrict = districtRepository.save(DistrictFixture.createDistrict(busan, "금정구"));
        TravelPlace busanPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithJungGuDistance(
                        country,
                        busan,
                        busanDistrict,
                        attractionContentType,
                        "부산 여행지",
                        100000
                )
        );
        TravelImage busanThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지2", false));

        Set<Long> placeIds = Set.of(jungguPlace.getPlaceId(), gangnamPlace.getPlaceId(), busanPlace.getPlaceId());

        // when
        List<PlaceRegionQueryDto> response = travelPlaceRepository.findAllByIdsWithLocationAndThumbnail(placeIds);


        // then
        assertThat(response).hasSize(3)
                .extracting(PlaceRegionQueryDto::city, PlaceRegionQueryDto::district, PlaceRegionQueryDto::thumbnailS3ObjectKey)
                .containsExactlyInAnyOrder(
                        tuple(jungguPlace.getCity().getCityName(), jungguPlace.getDistrict().getDistrictName(), null),
                        tuple(gangnamPlace.getCity().getCityName(), gangnamPlace.getDistrict().getDistrictName(), gangnamThumb.getS3ObjectKey()),
                        tuple(busanPlace.getCity().getCityName(), busanDistrict.getDistrictName(), busanThumb.getS3ObjectKey())
                );
    }


    @Test
    @DisplayName("인기 여행지 조회 - 전체")
    void findPopularTravelPlaces_ALL(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        1
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        TravelPlace jungguPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );
        TravelImage jungguThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(jungguPlace, "test1", true));

        City busan = cityRepository.save(CityFixture.createCity(country, "부산광역시"));
        District busanDistrict = districtRepository.save(DistrictFixture.createDistrict(busan, "금정구"));
        TravelPlace busanPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        busan,
                        busanDistrict,
                        attractionContentType,
                        "부산 여행지",
                        2
                )
        );
        TravelImage busanThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지2", false));

        City jeolla = cityRepository.save(CityFixture.createCity(country, "전남광주통합특별시"));
        District jeollaDistrict = districtRepository.save(DistrictFixture.createDistrict(busan, "보성구"));
        TravelPlace jeollaPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        jeolla,
                        jeollaDistrict,
                        attractionContentType,
                        "전라 여행지",
                        3
                )
        );

        // when
        List<PlaceCardQueryDto> response = travelPlaceRepository.findPopularTravelPlaces(CityType.ALL);

        // then
        assertThat(response).hasSize(3)
                .extracting(
                        PlaceCardQueryDto::placeName,
                        PlaceCardQueryDto::thumbnailS3ObjectKey
                )
                .containsExactly(
                        tuple(busanPlace.getPlaceName(), busanThumb.getS3ObjectKey()),
                        tuple(gangnamPlace.getPlaceName(), gangnamThumb.getS3ObjectKey()),
                        tuple(jungguPlace.getPlaceName(), jungguThumb.getS3ObjectKey())
                );

    }

    @Test
    @DisplayName("인기 여행지 조회 - 전라도")
    void findPopularTravelPlaces_JEOLLA(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        1
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );

        City jeolla1 = cityRepository.save(CityFixture.createCity(country, "전북특별자치도"));
        District jeolla1District = districtRepository.save(DistrictFixture.createDistrict(jeolla1, "고창군"));
        TravelPlace jeollaPlace1 = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        jeolla1,
                        jeolla1District,
                        attractionContentType,
                        "고창 여행지",
                        1
                )
        );
        TravelImage jeolla1Thumbnail = travelImageRepository.save(TravelImageFixture.createTravelImage(jeollaPlace1, "부산이미지1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(jeollaPlace1, "부산이미지2", false));

        City jeolla2 = cityRepository.save(CityFixture.createCity(country, "전남광주통합특별시"));
        District jeolla2District = districtRepository.save(DistrictFixture.createDistrict(jeolla2, "보성구"));
        TravelPlace jeollaPlace2 = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        jeolla2,
                        jeolla2District,
                        sportsContentType,
                        "보성 여행지",
                        2
                )
        );
        TravelImage jeolla2Thumbnail = travelImageRepository.save(TravelImageFixture.createTravelImage(jeollaPlace2, "부산이미지1", true));


        // when
        List<PlaceCardQueryDto> response = travelPlaceRepository.findPopularTravelPlaces(CityType.JEOLLA);

        // then
        assertThat(response).hasSize(2)
                .extracting(
                        PlaceCardQueryDto::placeName,
                        PlaceCardQueryDto::thumbnailS3ObjectKey
                )
                .containsExactly(
                        tuple(jeollaPlace2.getPlaceName(), jeolla2Thumbnail.getS3ObjectKey()),
                        tuple(jeollaPlace1.getPlaceName(), jeolla1Thumbnail.getS3ObjectKey())
                );

    }


    @Test
    @DisplayName("인기 여행지 조회 시 데이터 없는 경우")
    void findPopularTravelPlaces_empty(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1"
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, junggu, sportsContentType, "여행지2"));

        // when
        List<PlaceCardQueryDto> response = travelPlaceRepository.findPopularTravelPlaces(CityType.JEOLLA);

        // then
        assertThat(response.size()).isEqualTo(0);
        assertThat(response).isEmpty();

    }


    @Test
    @DisplayName("추천 테마 여행지 조회 - 전체")
    void findRecommendTravelPlaces_ALL(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        10
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        TravelPlace jungguPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        0
                )
        );
        TravelImage jungguPlaceThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(jungguPlace, "test1", true));


        City busan = cityRepository.save(CityFixture.createBusan(country));
        District busanDistrict = districtRepository.save(DistrictFixture.createDistrict(busan, "금정구"));
        ContentType cultureContentType = contentTypeRepository.save(ContentTypeFixture.createContentType(CULTURE));
        TravelPlace busanPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        busan,
                        busanDistrict,
                        cultureContentType,
                        "여행지3",
                        23
                )
        );
        TravelImage busanThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(busanPlace, "부산이미지2", false));

        City jeolla = cityRepository.save(CityFixture.createCity(country, "전라남도"));
        District jeollaDistrict = districtRepository.save(DistrictFixture.createDistrict(busan, "보성구"));
        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        jeolla,
                        jeollaDistrict,
                        attractionContentType,
                        "여행지4",
                        50
                )
        );

        // when
        List<ThemePlaceRow> response = ALL.getApiContentTypeCodes().stream()
                .flatMap(code -> travelPlaceRepository.findRecommendTravelPlacesByTheme(code).stream())
                .toList();

        // then
        assertThat(response).hasSize(3)
                .extracting(
                        ThemePlaceRow::getPlaceName,
                        ThemePlaceRow::getThumbnailS3ObjectKey
                )
                .containsExactlyInAnyOrder(
                        tuple(busanPlace.getPlaceName(), busanThumb.getS3ObjectKey()),
                        tuple(gangnamPlace.getPlaceName(), gangnamThumb.getS3ObjectKey()),
                        tuple(jungguPlace.getPlaceName(), jungguPlaceThumb.getS3ObjectKey())
                );
    }

    @Test
    @DisplayName("추천 테마 여행지 조회 - 관광지")
    void findRecommendTravelPlaces_ATTRACTIONS(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1",
                        0
                )
        );
        TravelImage gangnamThumb = travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2",
                        1)
        );

        City jeolla1 = cityRepository.save(CityFixture.createCity(country, "전북특별자치도"));
        District jeolla1District = districtRepository.save(DistrictFixture.createDistrict(jeolla1, "고창군"));
        ContentType cultureContentType = contentTypeRepository.save(ContentTypeFixture.createContentType(CULTURE));
        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        jeolla1,
                        jeolla1District,
                        cultureContentType,
                        "여행지3",
                        2
                )
        );

        City jeolla2 = cityRepository.save(CityFixture.createCity(country, "전라남도"));
        District jeolla2District = districtRepository.save(DistrictFixture.createDistrict(jeolla2, "보성구"));
        TravelPlace jeollaPlace2 = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlaceWithBookmarkCnt(
                        country,
                        jeolla2,
                        jeolla2District,
                        attractionContentType,
                        "여행지4",
                        3
                )
        );
        TravelImage jellaPlace2Thumb = travelImageRepository.save(TravelImageFixture.createTravelImage(jeollaPlace2, "부산이미지1", true));


        // when
        List<ThemePlaceRow> response = travelPlaceRepository.findRecommendTravelPlacesByTheme(ATTRACTIONS.getApiContentTypeCode());

        // then
        assertThat(response).hasSize(2)
                .extracting(
                        ThemePlaceRow::getPlaceName,
                        ThemePlaceRow::getThumbnailS3ObjectKey
                )
                .containsExactlyInAnyOrder(
                        tuple(jeollaPlace2.getPlaceName(), jellaPlace2Thumb.getS3ObjectKey()),
                        tuple(gangnamPlace.getPlaceName(), gangnamThumb.getS3ObjectKey())
                );

    }


    @Test
    @DisplayName("추천 테마 여행지 조회 시 데이터 없는 경우")
    void findRecommendTravelPlaces_empty(){
        // given
        TravelPlace gangnamPlace = travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        gangnam,
                        attractionContentType,
                        "여행지1"
                )
        );
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test1", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(gangnamPlace, "test2", false));

        travelPlaceRepository.save(
                TravelPlaceFixture.createTravelPlace(
                        country,
                        city,
                        junggu,
                        sportsContentType,
                        "여행지2"
                )
        );


        // when
        List<ThemePlaceRow> response = travelPlaceRepository.findRecommendTravelPlacesByTheme(FOOD.getApiContentTypeCode());

        // then
        assertThat(response.size()).isEqualTo(0);
        assertThat(response).isEmpty();

    }

    @Test
    @DisplayName("북마크 횟수 증가")
    void increaseBookmarkCnt() {
        // given
        TravelPlace place = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, junggu, attractionContentType, "테스트"));
        int bookmarkCnt = place.getBookmarkCnt();

        // when
        travelPlaceRepository.increaseBookmarkCnt(place.getPlaceId());

        // then
        em.flush();
        em.clear();

        TravelPlace findPlace = travelPlaceRepository.findById(place.getPlaceId()).orElseThrow();
        assertThat(findPlace.getBookmarkCnt()).isEqualTo(bookmarkCnt+1);
    }


    @Test
    @DisplayName("북마크 횟수 감소")
    void decreaseBookmarkCnt() {
        // given
        TravelPlace place = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, junggu, attractionContentType, "테스트"));
        travelPlaceRepository.increaseBookmarkCnt(place.getPlaceId());

        // when
        int updated = travelPlaceRepository.decreaseBookmarkCnt(place.getPlaceId());

        // then
        em.flush();
        em.clear();

        TravelPlace findPlace = travelPlaceRepository.findById(place.getPlaceId()).orElseThrow();
        assertThat(findPlace.getBookmarkCnt()).isEqualTo(0);
        assertThat(updated).isEqualTo(1);
    }

    @Test
    @DisplayName("북마크 횟수 감소 시 bookmarkCnt 값이 0 이하여서 실행 안된 경우")
    void decreaseBookmarkCnt_lessThanZero() {
        // given
        TravelPlace place = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, junggu, attractionContentType, "테스트"));

        // when
        int updated = travelPlaceRepository.decreaseBookmarkCnt(place.getPlaceId());

        // then
        em.flush();
        em.clear();

        TravelPlace findPlace = travelPlaceRepository.findById(place.getPlaceId()).orElseThrow();
        assertThat(findPlace.getBookmarkCnt()).isEqualTo(0);
        assertThat(updated).isEqualTo(0);
    }
}
