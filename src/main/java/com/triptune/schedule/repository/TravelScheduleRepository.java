package com.triptune.schedule.repository;

import com.triptune.schedule.entity.TravelSchedule;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface TravelScheduleRepository extends JpaRepository<TravelSchedule, Long>, TravelScheduleRepositoryCustom {

    @Query("SELECT s.routeVersion FROM TravelSchedule s WHERE s.scheduleId = :scheduleId")
    Optional<Integer> findRouteVersionById(@Param("scheduleId") Long scheduleId);

    @Modifying
    @Query("""
        UPDATE TravelSchedule s
        SET s.scheduleName = :scheduleName,
            s.startDate = :startDate,
            s.endDate = :endDate,
            s.scheduleVersion = :scheduleVersion + 1,
            s.updatedAt = now()
        WHERE s.scheduleId = :scheduleId
            AND s.scheduleVersion = :scheduleVersion
    """)
    int updateSchedule(@Param("scheduleId") Long scheduleId,
                        @Param("scheduleName") String scheduleName,
                        @Param("startDate") LocalDate startDate,
                        @Param("endDate") LocalDate endDate,
                        @Param("scheduleVersion") int scheduleVersion);


    @Modifying
    @Query("""
        UPDATE TravelSchedule s
        SET s.routeVersion = :routeVersion + 1,
            s.updatedAt = now()
        WHERE s.scheduleId = :scheduleId
            AND s.routeVersion = :routeVersion
    """)
    int increaseRouteVersion(@Param("scheduleId") Long scheduleId, @Param("routeVersion") int routeVersion);

    @Modifying
    @Query("DELETE FROM TravelSchedule s WHERE s.scheduleId = :scheduleId")
    void deleteByScheduleId(@Param("scheduleId") Long scheduleId);
}
