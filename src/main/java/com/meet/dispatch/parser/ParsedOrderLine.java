package com.meet.dispatch.parser;

public record ParsedOrderLine(
        int pageNumber,
        String orderId,
        String skuCode,
        int quantity,
        String courier
) {
}