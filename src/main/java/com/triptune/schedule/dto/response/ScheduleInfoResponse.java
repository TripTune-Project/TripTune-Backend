package com.triptune.schedule.dto.response;

import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto;
import com.triptune.attendee.service.dto.AuthorDTO;
import com.triptune.attendee.enums.AttendeeRole;
import com.triptune.global.util.TimeUtils;
import com.triptune.schedule.repository.dto.ScheduleInfoQueryDto2;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;


@Getter
@NoArgsConstructor
public class ScheduleInfoResponse {
    private Long scheduleId;
    private AttendeeRole role;
    private String scheduleName;
    private LocalDate startDate;
    private LocalDate endDate;
    private String sinceUpdate;
    private String thumbnailUrl;
    private AuthorDTO author;

    @Builder
    public ScheduleInfoResponse(Long scheduleId, AttendeeRole role, String scheduleName, LocalDate startDate, LocalDate endDate, String sinceUpdate, String thumbnailUrl, AuthorDTO author) {
        this.scheduleId = scheduleId;
        this.role = role;
        this.scheduleName = scheduleName;
        this.startDate = startDate;
        this.endDate = endDate;
        this.sinceUpdate = sinceUpdate;
        this.thumbnailUrl = thumbnailUrl;
        this.author = author;
    }

    public static ScheduleInfoResponse of(ScheduleInfoQueryDto scheduleInfo, String thumbnailUrl, String authorNickname, String authorProfileUrl){
        return ScheduleInfoResponse.builder()
                .scheduleId(scheduleInfo.scheduleId())
                .role(scheduleInfo.attendeeRole())
                .scheduleName(scheduleInfo.scheduleName())
                .startDate(scheduleInfo.startDate())
                .endDate(scheduleInfo.endDate())
                .sinceUpdate(getSinceUpdate(scheduleInfo.updatedAt(), scheduleInfo.createdAt()))
                .thumbnailUrl(thumbnailUrl)
                .author(new AuthorDTO(authorNickname, authorProfileUrl))
                .build();
    }


    private static String getSinceUpdate(LocalDateTime updatedAt, LocalDateTime createdAt){
        String sinceUp = "";

        if (updatedAt != null){
            sinceUp = TimeUtils.timeDuration(updatedAt);
        } else if(createdAt != null){
            sinceUp = TimeUtils.timeDuration(createdAt);
        }

        return sinceUp;
    }

}
