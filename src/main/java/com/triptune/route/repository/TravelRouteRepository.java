package com.triptune.route.repository;

import com.triptune.route.entity.TravelRoute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TravelRouteRepository extends JpaRepository<TravelRoute, Long>, TravelRouteRepositoryCustom{

    List<TravelRoute> findAllByTravelSchedule_ScheduleId(Long scheduleId);
    Optional<TravelRoute> findByRouteIdAndTravelSchedule_ScheduleId(Long routeId, Long scheduleId);

    @Modifying
    @Query("DELETE FROM TravelRoute r WHERE r.travelSchedule.scheduleId = :scheduleId")
    void deleteAllByScheduleId(@Param("scheduleId") Long scheduleId);

    @Query("""
        SELECT COALESCE(MAX(r.routeOrder), 0)
        FROM TravelRoute r
        WHERE r.travelSchedule.scheduleId = :scheduleId
    """)
    int findLastRouteOrder(@Param("scheduleId") Long scheduleId);

    @Modifying
    @Query("DELETE FROM TravelRoute r WHERE r.travelSchedule.scheduleId IN :authorScheduleIds")
    void deleteAllByScheduleIds(@Param("authorScheduleIds") List<Long> authorScheduleIds);

    @Modifying
    @Query("""
        UPDATE TravelRoute r
        SET r.routeOrder = r.routeOrder - 1
        WHERE r.travelSchedule.scheduleId = :scheduleId
            AND r.routeOrder > :deleteRouteOrder
    """)
    void decreaseOrderAfterOrder(@Param("scheduleId") Long scheduleId, @Param("deleteRouteOrder") int deleteRouteOrder);

}
