package com.triptune.travel.repository;

import com.querydsl.core.types.*;
import com.querydsl.core.types.dsl.*;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.JPQLQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.triptune.global.util.PageUtils;
import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.repository.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.querydsl.core.types.dsl.Expressions.constant;
import static com.querydsl.core.types.dsl.MathExpressions.*;
import static com.triptune.common.entity.QCity.city;
import static com.triptune.common.entity.QCountry.country;
import static com.triptune.common.entity.QDistrict.district;
import static com.triptune.travel.entity.QTravelImage.travelImage;
import static com.triptune.travel.entity.QTravelPlace.travelPlace;

@Repository
@RequiredArgsConstructor
public class TravelPlaceRepositoryCustomImpl implements TravelPlaceRepositoryCustom {
    private static final int CAROUSEL_LIMIT = 20;

    private final JPAQueryFactory jpaQueryFactory;


    @Override
    public Page<PlaceDistanceQueryDto> findAllByLocation(Pageable pageable, PlaceLocationRequest locationRequest, int radius) {
        NumberExpression<Double> haversineExpression = getDistanceExpression(locationRequest.getLatitude(), locationRequest.getLongitude());
        BooleanExpression loeCondition = haversineExpression.loe(radius);

        List<PlaceDistanceQueryDto> content = jpaQueryFactory
                .select(selectPlaceDistance(haversineExpression))
                .from(travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .where(loeCondition)
                .orderBy(
                        haversineExpression.asc(),
                        travelPlace.placeId.asc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements(loeCondition);
        return PageUtils.createPage(content, pageable, totalElements);
    }

    @Override
    public Page<PlaceBasicDistanceQueryDto> findAllByJungGu(Pageable pageable) {
        List<PlaceBasicDistanceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceBasicDistanceQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName,
                        travelPlace.distanceFromJunggu))
                .from(travelPlace)
                .orderBy(
                        travelPlace.distanceFromJunggu.asc(),
                        travelPlace.placeId.asc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements();
        return PageUtils.createPage(content, pageable, totalElements);
    }


    @Override
    public Page<PlaceDistanceQueryDto> searchAllByLocation(Pageable pageable, PlaceSearchRequest searchRequest) {
        String keyword = searchRequest.getKeyword();
        BooleanExpression keywordCondition = keywordContains(keyword);

        NumberExpression<Double> distanceExpression = getDistanceExpression(searchRequest.getLatitude(), searchRequest.getLongitude());

        List<PlaceDistanceQueryDto> content = jpaQueryFactory
                .select(selectPlaceDistance(distanceExpression))
                .from(travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .where(keywordCondition)
                .orderBy(accuracyOrder(keyword, distanceExpression.asc()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements(keywordCondition);
        return PageUtils.createPage(content, pageable, totalElements);
    }


    @Override
    public Page<PlaceDistanceQueryDto> searchAllByJungGu(Pageable pageable, String keyword) {
        BooleanExpression keywordCondition = keywordContains(keyword);

        List<PlaceDistanceQueryDto> content = jpaQueryFactory
                .select(selectPlaceDistance(travelPlace.distanceFromJunggu))
                .from(travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .where(keywordCondition)
                .orderBy(accuracyOrder(keyword, travelPlace.distanceFromJunggu.asc()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements(keywordCondition);
        return PageUtils.createPage(content, pageable, totalElements);
    }


    @Override
    public Page<PlaceQueryDto> searchAllWithoutDistance(Pageable pageable, String keyword) {
        BooleanExpression keywordCondition = keywordContains(keyword);

        List<PlaceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceQueryDto.class,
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
                .from(travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .where(keywordCondition)
                .orderBy(accuracyOrder(keyword, null))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements(keywordCondition);

        return PageUtils.createPage(content, pageable, totalElements);
    }

    @Override
    public Page<PlaceBasicQueryDto> findAllByJungGuWithoutDistance(Pageable pageable) {
        List<PlaceBasicQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceBasicQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName))
                .from(travelPlace)
                .orderBy(
                        travelPlace.distanceFromJunggu.asc(),
                        travelPlace.placeId.asc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        long totalElements = countTotalElements();

        return PageUtils.createPage(content, pageable, totalElements);
    }


    private Long countTotalElements() {
        return jpaQueryFactory
                .select(travelPlace.count())
                .from(travelPlace)
                .fetchOne();
    }

    @Override
    public List<PlaceRegionQueryDto> findAllByIdsWithLocationAndThumbnail(Set<Long> placeIds) {
        return jpaQueryFactory
                .select(Projections.constructor(PlaceRegionQueryDto.class,
                        travelPlace.placeId,
                        country.countryName,
                        city.cityName,
                        district.districtName,
                        travelImage.s3ObjectKey))
                .from(travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .leftJoin(travelPlace.travelImages, travelImage)
                .on(travelImage.isThumbnail.isTrue())
                .where(travelPlace.placeId.in(placeIds))
                .fetch();
    }



    @Override
    public List<PlaceCardQueryDto> findPopularTravelPlaces(CityType cityType) {
        return jpaQueryFactory
                .select(Projections.constructor(PlaceCardQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.placeName,
                        travelImage.s3ObjectKey))
                .from(travelPlace)
                .join(travelPlace.travelImages, travelImage)
                .on(travelImage.isThumbnail.isTrue())
                .where(travelPlace.city.cityName.in(cityType.getDbCityGrouping()))
                .orderBy(
                        travelPlace.bookmarkCnt.desc(),
                        travelPlace.placeId.desc()
                )
                .limit(CAROUSEL_LIMIT)
                .fetch();
    }


    private JPQLQuery<String> findThumbnailS3ObjectKey(){
        return JPAExpressions
                .select(travelImage.s3ObjectKey)
                .from(travelImage)
                .where(travelImage.travelPlace.placeId.eq(travelPlace.placeId),
                        travelImage.isThumbnail.isTrue())
                .limit(1);
    }

    private Long countTotalElements(BooleanExpression expression) {
        return jpaQueryFactory
                .select(travelPlace.count())
                .from(travelPlace)
                .join(travelPlace.country, country)
                .join(travelPlace.city, city)
                .join(travelPlace.district, district)
                .where(expression)
                .fetchOne();
    }


    private NumberExpression<Double> getDistanceExpression(double latDeg, double lonDeg) {
        double earthRadius = 6371.0;

        // haversine 공식을 적용하여 거리 계산
        NumberExpression<Double> cosValue =
                sin(radians(constant(latDeg)))
                        .multiply(sin(radians(travelPlace.latitude)))
                        .add(
                                cos(radians(constant(latDeg)))
                                        .multiply(cos(radians(travelPlace.latitude)))
                                        .multiply(cos(radians(constant(lonDeg))
                                                .subtract(radians(travelPlace.longitude))))
                        );

        NumberExpression<Double> clamped = Expressions.numberTemplate(
                Double.class, "least(1.0, greatest(-1.0, {0}))", cosValue);

        return acos(clamped).multiply(earthRadius);
    }


    private BooleanExpression keywordContains(String keyword) {
        return country.countryName.contains(keyword)
                .or(city.cityName.contains(keyword))
                .or(district.districtName.contains(keyword))
                .or(travelPlace.placeName.contains(keyword));
    }


    private OrderSpecifier<?>[] accuracyOrder(String keyword, OrderSpecifier<?> distanceOrder){
        List<OrderSpecifier<?>> orders = new ArrayList<>(List.of(
                accuracyRank(travelPlace.placeName, keyword),
                accuracyRank(city.cityName, keyword),
                accuracyRank(district.districtName, keyword),
                accuracyRank(country.countryName, keyword)
        ));

        if (distanceOrder != null){
            orders.add(distanceOrder);
        }

        orders.add(travelPlace.placeId.asc());
        return orders.toArray(new OrderSpecifier<?>[0]);
    }


    private OrderSpecifier<Integer> accuracyRank(StringExpression field, String keyword){
        return new CaseBuilder()
                .when(field.eq(keyword)).then(0)
                .when(field.startsWith(keyword)).then(1)
                .when(field.endsWith(keyword)).then(2)
                .when(field.contains(keyword)).then(3)
                .otherwise(4)
                .asc();
    }


    private ConstructorExpression<PlaceDistanceQueryDto> selectPlaceDistance(Expression<Double> distance){
        return Projections.constructor(PlaceDistanceQueryDto.class,
                travelPlace.placeId,
                country.countryName,
                city.cityName,
                district.districtName,
                travelPlace.address,
                travelPlace.detailAddress,
                travelPlace.latitude,
                travelPlace.longitude,
                travelPlace.placeName,
                findThumbnailS3ObjectKey(),
                distance);
    }






}
