package com.triptune.travel.repository;

import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.JPQLQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.triptune.global.util.PageUtils;
import com.triptune.travel.dto.request.PlaceLocationRequest;
import com.triptune.travel.dto.request.PlaceSearchRequest;
import com.triptune.travel.enums.CityType;
import com.triptune.travel.enums.ThemeType;
import com.triptune.travel.repository.dto.PlaceDistanceQueryDto;
import com.triptune.travel.repository.dto.PlaceQueryDto;
import com.triptune.travel.repository.dto.PlaceSimpleQueryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;

import static com.querydsl.core.types.dsl.Expressions.constant;
import static com.querydsl.core.types.dsl.MathExpressions.*;
import static com.triptune.travel.entity.QTravelImage.travelImage;
import static com.triptune.travel.entity.QTravelPlace.travelPlace;

@Repository
@RequiredArgsConstructor
public class TravelPlaceRepositoryCustomImpl implements TravelPlaceRepositoryCustom {
    private static final int CAROUSEL_LIMIT = 20;

    private final JPAQueryFactory jpaQueryFactory;


    @Override
    public Page<PlaceDistanceQueryDto> findNearByTravelPlaces(Pageable pageable, PlaceLocationRequest placeLocationRequest, int radius) {
        NumberExpression<Double> haversineExpression = getHaversineFormula(placeLocationRequest.getLatitude(), placeLocationRequest.getLongitude());

        BooleanExpression loeExpression = haversineExpression.loe(radius);

        List<PlaceDistanceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceDistanceQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.country.countryName,
                        travelPlace.city.cityName,
                        travelPlace.district.districtName,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName,
                        findThumbnailS3ObjectKey(),
                        haversineExpression.as("distance")))
                .from(travelPlace)
                .where(loeExpression)
                .orderBy(
                        haversineExpression.asc(),
                        travelPlace.placeId.desc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        int totalElements = countTotalElements(loeExpression);

        return PageUtils.createPage(content, pageable, totalElements);
    }



    @Override
    public Page<PlaceDistanceQueryDto> searchTravelPlacesWithLocation(Pageable pageable, PlaceSearchRequest placeSearchRequest) {
        String keyword = placeSearchRequest.getKeyword();

        BooleanExpression booleanExpression = travelPlace.country.countryName.contains(keyword)
                .or(travelPlace.city.cityName.contains(keyword))
                .or(travelPlace.district.districtName.contains(keyword))
                .or(travelPlace.placeName.contains(keyword));

        NumberExpression<Double> haversineExpression = getHaversineFormula(placeSearchRequest.getLatitude(), placeSearchRequest.getLongitude());

        List<PlaceDistanceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceDistanceQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.country.countryName,
                        travelPlace.city.cityName,
                        travelPlace.district.districtName,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName,
                        findThumbnailS3ObjectKey(),
                        haversineExpression.as("distance")))
                .from(travelPlace)
                .where(booleanExpression)
                .orderBy(accuracyOrder(keyword))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        int totalElements = countTotalElements(booleanExpression);

        return PageUtils.createPage(content, pageable, totalElements);
    }


    @Override
    public Page<PlaceDistanceQueryDto> searchTravelPlacesWithoutLocation(Pageable pageable, String keyword) {
        BooleanExpression booleanExpression = travelPlace.country.countryName.contains(keyword)
                .or(travelPlace.city.cityName.contains(keyword))
                .or(travelPlace.district.districtName.contains(keyword))
                .or(travelPlace.placeName.contains(keyword));



        List<PlaceDistanceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceDistanceQueryDto.class,
                                travelPlace.placeId,
                                travelPlace.country.countryName,
                                travelPlace.city.cityName,
                                travelPlace.district.districtName,
                                travelPlace.address,
                                travelPlace.detailAddress,
                                travelPlace.latitude,
                                travelPlace.longitude,
                                travelPlace.placeName,
                                findThumbnailS3ObjectKey(),
                                Expressions.nullExpression(Double.class)))
                .from(travelPlace)
                .where(booleanExpression)
                .orderBy(accuracyOrder(keyword))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        int totalElements = countTotalElements(booleanExpression);

        return PageUtils.createPage(content, pageable, totalElements);
    }




    @Override
    public Page<PlaceQueryDto> searchTravelPlaces(Pageable pageable, String keyword) {
        BooleanExpression booleanExpression = travelPlace.country.countryName.contains(keyword)
                .or(travelPlace.city.cityName.contains(keyword))
                .or(travelPlace.district.districtName.contains(keyword))
                .or(travelPlace.placeName.contains(keyword));

        List<PlaceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.country.countryName,
                        travelPlace.city.cityName,
                        travelPlace.district.districtName,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName,
                        findThumbnailS3ObjectKey()))
                .from(travelPlace)
                .where(booleanExpression)
                .orderBy(accuracyOrder(keyword))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        int totalElements = countTotalElements(booleanExpression);

        return PageUtils.createPage(content, pageable, totalElements);
    }



    @Override
    public Page<PlaceQueryDto> findNearbyTravelPlacesFromJungGu(Pageable pageable) {
        double jungGuLatDeg = 37.56397;
        double jungGuLongDeg = 126.997688;

        NumberExpression<Double> haversineExpression = getHaversineFormula(jungGuLatDeg, jungGuLongDeg);

        List<PlaceQueryDto> content = jpaQueryFactory
                .select(Projections.constructor(PlaceQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.country.countryName,
                        travelPlace.city.cityName,
                        travelPlace.district.districtName,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.latitude,
                        travelPlace.longitude,
                        travelPlace.placeName,
                        findThumbnailS3ObjectKey()))
                .from(travelPlace)
                .orderBy(
                        haversineExpression.asc(),
                        travelPlace.placeId.desc()
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        int totalElements = countTotalTravelPlaces();

        return PageUtils.createPage(content, pageable, totalElements);
    }

    private int countTotalTravelPlaces() {
        Long totalElements = jpaQueryFactory
                .select(travelPlace.count())
                .from(travelPlace)
                .fetchOne();

        return totalElements == null ? 0 : totalElements.intValue();
    }


    @Override
    public Integer countTotalElements(BooleanExpression expression) {
        Long totalElements = jpaQueryFactory
                .select(travelPlace.count())
                .from(travelPlace)
                .where(expression)
                .fetchOne();

        return totalElements == null ? 0 : totalElements.intValue();
    }

    @Override
    public List<PlaceSimpleQueryDto> findPopularTravelPlaces(CityType cityType) {
        return jpaQueryFactory
                .select(Projections.constructor(PlaceSimpleQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.placeName,
                        travelImage.s3ObjectKey
                ))
                .from(travelPlace)
                .leftJoin(travelPlace.travelImages, travelImage)
                .on(travelImage.isThumbnail.isTrue())
                .where(travelPlace.city.cityName.in(cityType.getDbCityGrouping()))
                .orderBy(
                        travelPlace.bookmarkCnt.desc(),
                        travelPlace.placeId.desc()
                )
                .limit(CAROUSEL_LIMIT)
                .fetch();
    }

    @Override
    public List<PlaceSimpleQueryDto> findRecommendTravelPlaces(ThemeType themeType) {
        return jpaQueryFactory
                .select(Projections.constructor(PlaceSimpleQueryDto.class,
                        travelPlace.placeId,
                        travelPlace.address,
                        travelPlace.detailAddress,
                        travelPlace.placeName,
                        travelImage.s3ObjectKey))
                .from(travelPlace)
                .leftJoin(travelPlace.travelImages, travelImage)
                .on(travelImage.isThumbnail.isTrue())
                .where(themeTypeCondition(themeType))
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

    private NumberExpression<Double> getHaversineFormula(double latDeg, double lonDeg){
        double earthRadius = 6371.0;

        // haversine 공식을 적용하여 거리 계산
        return acos(
                sin(radians(constant(latDeg)))
                        .multiply(sin(radians(travelPlace.latitude)))
                        .add(
                                cos(radians(constant(latDeg)))
                                        .multiply(cos(radians(travelPlace.latitude)))
                                        .multiply(cos(radians(constant(lonDeg))
                                                .subtract(radians(travelPlace.longitude))))
                        )
        ).multiply(earthRadius);
    }


    private BooleanExpression themeTypeCondition(ThemeType themeType){
        if (themeType == ThemeType.ALL){
            return null;
        }

        return travelPlace.contentType.apiContentTypeCode.eq(themeType.getApiContentTypeCode());
    }


    private OrderSpecifier<?>[] accuracyOrder(String keyword){
        return new OrderSpecifier[]{
                new CaseBuilder()
                        .when(travelPlace.placeName.eq(keyword)).then(0)
                        .when(travelPlace.placeName.startsWith(keyword)).then(1)
                        .when(travelPlace.placeName.endsWith(keyword)).then(2)
                        .when(travelPlace.placeName.contains(keyword)).then(3)
                        .otherwise(4)
                        .asc(),
                new CaseBuilder()
                        .when(travelPlace.country.countryName.eq(keyword)).then(0)
                        .when(travelPlace.country.countryName.startsWith(keyword)).then(1)
                        .when(travelPlace.country.countryName.endsWith(keyword)).then(2)
                        .when(travelPlace.country.countryName.contains(keyword)).then(3)
                        .otherwise(4)
                        .asc(),
                new CaseBuilder()
                        .when(travelPlace.city.cityName.eq(keyword)).then(0)
                        .when(travelPlace.city.cityName.startsWith(keyword)).then(1)
                        .when(travelPlace.city.cityName.endsWith(keyword)).then(2)
                        .when(travelPlace.city.cityName.contains(keyword)).then(3)
                        .otherwise(4)
                        .asc(),
                new CaseBuilder()
                        .when(travelPlace.district.districtName.eq(keyword)).then(0)
                        .when(travelPlace.district.districtName.startsWith(keyword)).then(1)
                        .when(travelPlace.district.districtName.endsWith(keyword)).then(2)
                        .when(travelPlace.district.districtName.contains(keyword)).then(3)
                        .otherwise(4)
                        .asc(),
                travelPlace.placeId.desc()
        };

    }




}
