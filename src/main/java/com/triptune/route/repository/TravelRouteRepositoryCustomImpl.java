package com.triptune.route.repository;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.JPQLQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.triptune.global.util.PageUtils;
import com.triptune.route.entity.TravelRoute;
import com.triptune.route.repository.dto.RouteQueryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

import static com.triptune.common.entity.QCity.city;
import static com.triptune.common.entity.QCountry.country;
import static com.triptune.common.entity.QDistrict.district;
import static com.triptune.route.entity.QTravelRoute.travelRoute;
import static com.triptune.travel.entity.QTravelImage.travelImage;
import static com.triptune.travel.entity.QTravelPlace.travelPlace;

@Repository
@RequiredArgsConstructor
public class TravelRouteRepositoryCustomImpl implements TravelRouteRepositoryCustom{

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public Page<RouteQueryDto> findAllByScheduleId(Pageable pageable, Long scheduleId) {

        List<RouteQueryDto> contents = jpaQueryFactory
                .select(Projections.constructor(RouteQueryDto.class,
                        travelRoute.routeId,
                        travelRoute.routeOrder,
                        travelPlace.placeId,
                        country.countryName,
                        city.cityName,
                        district.districtName,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName,
                        findThumbnailS3ObjectKey()))
                .from(travelRoute)
                .join(travelRoute.travelPlace, travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .where(scheduleIdEq(scheduleId))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .orderBy(travelRoute.routeOrder.asc())
                .fetch();

        int totalElements = countTotalElements(scheduleId);
        return PageUtils.createPage(contents, pageable, totalElements);
    }

    private JPQLQuery<String> findThumbnailS3ObjectKey(){
        return JPAExpressions
                .select(travelImage.s3ObjectKey)
                .from(travelImage)
                .where(travelImage.travelPlace.placeId.eq(travelRoute.travelPlace.placeId),
                        travelImage.isThumbnail.isTrue())
                .limit(1);
    }

    private Integer countTotalElements(Long scheduleId){
        Long totalElements = jpaQueryFactory
                .select(travelRoute.count())
                .from(travelRoute)
                .where(scheduleIdEq(scheduleId))
                .fetchOne();

        if (totalElements == null) totalElements = 0L;

        return totalElements.intValue();
    }

    @Override
    public List<TravelRoute> findRoutesAfterOrder(Long scheduleId, Integer routeOrder) {
        return jpaQueryFactory.select(travelRoute)
                .from(travelRoute)
                .where(scheduleIdEq(scheduleId),
                        travelRoute.routeOrder.gt(routeOrder))
                .orderBy(travelRoute.routeOrder.asc())
                .fetch();
    }


    private BooleanExpression scheduleIdEq(Long scheduleId){
        return travelRoute.travelSchedule.scheduleId.eq(scheduleId);
    }

}
