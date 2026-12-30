package com.triptune.attendee.repository;

import com.triptune.attendee.repository.dto.AuthorQueryDto;

import java.util.List;
import java.util.Set;

public interface TravelAttendeeRepositoryCustom {
    List<AuthorQueryDto> findAuthorByScheduleIds(Set<Long> scheduleIds);
}
