package com.triptune.chat.event;

import java.util.List;

public record ChatDeleteEvent(List<Long> scheduleIds) {
}
