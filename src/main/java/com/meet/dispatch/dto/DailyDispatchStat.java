package com.meet.dispatch.dto;

public record DailyDispatchStat(
        String date,
        long unitsDispatched,
        long ordersDispatched
) {
}