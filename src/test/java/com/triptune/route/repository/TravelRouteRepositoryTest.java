package com.triptune.route.repository;

import com.triptune.common.entity.ContentType;
import com.triptune.common.entity.City;
import com.triptune.common.entity.Country;
import com.triptune.common.entity.District;
import com.triptune.common.fixture.ContentTypeFixture;
import com.triptune.common.fixture.CityFixture;
import com.triptune.common.fixture.CountryFixture;
import com.triptune.common.fixture.DistrictFixture;
import com.triptune.common.repository.ContentTypeRepository;
import com.triptune.common.repository.CityRepository;
import com.triptune.common.repository.CountryRepository;
import com.triptune.common.repository.DistrictRepository;
import com.triptune.global.config.JpaConfig;
import com.triptune.global.config.QuerydslConfig;
import com.triptune.route.entity.TravelRoute;
import com.triptune.route.repository.dto.ThumbnailQueryDto;
import com.triptune.schedule.entity.TravelSchedule;
import com.triptune.route.fixture.TravelRouteFixture;
import com.triptune.schedule.fixture.TravelScheduleFixture;
import com.triptune.schedule.repository.TravelScheduleRepository;
import com.triptune.travel.entity.TravelImage;
import com.triptune.travel.entity.TravelPlace;
import com.triptune.travel.fixture.TravelImageFixture;
import com.triptune.travel.fixture.TravelPlaceFixture;
import com.triptune.travel.repository.TravelImageRepository;
import com.triptune.travel.repository.TravelPlaceRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.triptune.travel.enums.ThemeType.ATTRACTIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@Import({QuerydslConfig.class, JpaConfig.class})
@ActiveProfiles("h2")
class TravelRouteRepositoryTest  {

    @Autowired private TravelRouteRepository travelRouteRepository;
    @Autowired private TravelScheduleRepository travelScheduleRepository;
    @Autowired private CountryRepository countryRepository;
    @Autowired private CityRepository cityRepository;
    @Autowired private DistrictRepository districtRepository;
    @Autowired private TravelPlaceRepository travelPlaceRepository;
    @Autowired private ContentTypeRepository contentTypeRepository;
    @Autowired private TravelImageRepository travelImageRepository;
    @Autowired private EntityManager em;

    private TravelSchedule schedule;
    private TravelPlace place;

    private Country country;
    private City city;
    private District district;
    private ContentType contentType;

    @BeforeEach
    void setUp(){
        schedule = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트"));
        country = countryRepository.save(CountryFixture.createCountry());
        city = cityRepository.save(CityFixture.createSeoul(country));
        district = districtRepository.save(DistrictFixture.createDistrict(city, "부암동"));
        contentType = contentTypeRepository.save(ContentTypeFixture.createContentType(ATTRACTIONS));
        place = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(
                country,
                city,
                district,
                contentType,
                "여행지"
        ));
    }


    @Test
    @DisplayName("여행 루트 마지막 순서 조회 - 저장된 데이터 없는 경우")
    void findLastRouteOrder_emptyData() {
        // given
        // when
        int lastOrder = travelRouteRepository.findLastRouteOrder(schedule.getScheduleId());

        // then
        assertThat(lastOrder).isEqualTo(0);
    }


    @Test
    @DisplayName("여행 루트 마지막 순서 조회 - 저장된 데이터 있는 경우")
    void findLastRouteOrder_savedData() {
        // given
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 1));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 2));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 3));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 4));

        // when
        int lastOrder = travelRouteRepository.findLastRouteOrder(schedule.getScheduleId());

        // then
        assertThat(lastOrder).isEqualTo(4);
    }

    @Test
    @DisplayName("일정에 여행루트 모두 삭제")
    void deleteAllByScheduleId() {
        // given
        TravelRoute route1 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 1));
        TravelRoute route2 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 2));
        TravelRoute route3 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 3));
        TravelRoute route4 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 4));

        TravelSchedule schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("테스트2"));
        TravelRoute otherRoute = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule2, place, 1));

        // when
        travelRouteRepository.deleteAllByScheduleId(schedule.getScheduleId());

        // then
        em.flush();
        em.clear();

        List<TravelRoute> travelRoutes = travelRouteRepository.findAll();
        assertThat(travelRoutes).hasSize(1);
        assertThat(travelRoutes).doesNotContain(route1);
        assertThat(travelRoutes).doesNotContain(route2);
        assertThat(travelRoutes).doesNotContain(route3);
        assertThat(travelRoutes).doesNotContain(route4);
        assertThat(travelRoutes.get(0).getRouteId()).isEqualTo(otherRoute.getRouteId());
    }

    @Test
    @DisplayName("특정 여행루트 순서 이후 여행루트 데이터 조회")
    void findRoutesAfterOrder() {
        // given
        TravelRoute route1 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 1));
        TravelRoute route2 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 2));
        TravelRoute route3 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 3));
        TravelRoute route4 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 4));


        // when
        List<TravelRoute> response = travelRouteRepository.findRoutesAfterOrder(schedule.getScheduleId(), route2.getRouteOrder());

        // then
        assertThat(response).hasSize(2);
        assertThat(response)
                .extracting(
                        TravelRoute::getRouteId,
                        TravelRoute::getRouteOrder
                )
                .containsExactly(
                        tuple(route3.getRouteId(), route3.getRouteOrder()),
                        tuple(route4.getRouteId(), route4.getRouteOrder())
                );
    }

    @Test
    @DisplayName("일정들 여행루트 삭제")
    void deleteAllByScheduleIds() {
        // given
        TravelSchedule schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule1, place, 1));
        TravelSchedule schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정2"));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule2, place, 1));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule2, place, 2));
        TravelSchedule schedule3 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정3"));

        List<Long> scheduleIds = List.of(schedule1.getScheduleId(), schedule2.getScheduleId(), schedule3.getScheduleId());

        // when
        travelRouteRepository.deleteAllByScheduleIds(scheduleIds);

        // then
        em.flush();
        em.clear();

        List<TravelRoute> routes1 = travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule1.getScheduleId());
        assertThat(routes1).isEmpty();
        List<TravelRoute> routes2 = travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule2.getScheduleId());
        assertThat(routes2).isEmpty();
        List<TravelRoute> routes3 = travelRouteRepository.findAllByTravelSchedule_ScheduleId(schedule3.getScheduleId());
        assertThat(routes3).isEmpty();
    }

    @Test
    @DisplayName("기준 여행 루트 순서 이후 여행 루트 순서 하나씩 감소")
    void decreaseOrderAfterOrder() {
        // given
        TravelRoute route1 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 1));
        TravelRoute route2 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 2));
        TravelRoute route3 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 3));
        TravelRoute route4 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 4));
        TravelRoute route5 = travelRouteRepository.save(TravelRouteFixture.createRoute(schedule, place, 5));

        // when
        travelRouteRepository.decreaseOrderAfterOrder(schedule.getScheduleId(), 2);

        // then
        em.flush();
        em.clear();

        List<TravelRoute> routes = travelRouteRepository.findAll();
        assertThat(routes)
                .extracting(TravelRoute::getRouteId, TravelRoute::getRouteOrder)
                .containsExactly(
                        tuple(route1.getRouteId(), 1),
                        tuple(route2.getRouteId(), 2),
                        tuple(route3.getRouteId(), 2),
                        tuple(route4.getRouteId(), 3),
                        tuple(route5.getRouteId(), 4)
                );
    }

    @Test
    @DisplayName("일정 id로 썸네일 이미지들 조회")
    void findThumbnailsByScheduleIds() {
        // given

        TravelSchedule schedule1 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정1"));
        TravelSchedule schedule2 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정2"));
        TravelSchedule schedule3 = travelScheduleRepository.save(TravelScheduleFixture.createSchedule("일정3"));

        TravelPlace place1 = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, district,contentType, "여행지1"));
        TravelImage place1Thumb = travelImageRepository.save(TravelImageFixture.createTravelImage(place1, "여행지1_썸네일", true));
        travelImageRepository.save(TravelImageFixture.createTravelImage(place1, "여행지1_이미지", false));

        TravelPlace place2 = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, district,contentType, "여행지2"));
        TravelImage place2Thumb = travelImageRepository.save(TravelImageFixture.createTravelImage(place2, "여행지1_썸네일", true));

        TravelPlace place3 = travelPlaceRepository.save(TravelPlaceFixture.createTravelPlace(country, city, district,contentType, "여행지3"));

        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule1, place1, 1));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule1, place3, 2));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule2, place2, 1));
        travelRouteRepository.save(TravelRouteFixture.createRoute(schedule3, place3, 1));

        Set<Long> scheduleIds = new HashSet<>(List.of(schedule1.getScheduleId(), schedule2.getScheduleId(), schedule3.getScheduleId()));

        // when
        List<ThumbnailQueryDto> response = travelRouteRepository.findThumbnailsByScheduleIds(scheduleIds);

        // then
        assertThat(response).hasSize(3)
                .extracting(ThumbnailQueryDto::scheduleId, ThumbnailQueryDto::s3ObjectKey)
                .containsExactly(
                        tuple(schedule1.getScheduleId(), place1Thumb.getS3ObjectKey()),
                        tuple(schedule2.getScheduleId(), place2Thumb.getS3ObjectKey()),
                        tuple(schedule3.getScheduleId(), null)
                );
    }

}