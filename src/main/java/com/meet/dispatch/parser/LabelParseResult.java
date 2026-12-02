package com.meet.dispatch.parser;

import com.meet.dispatch.entity.UploadBatch;
import java.util.List;

public record LabelParseResult(
        UploadBatch.Marketplace marketplace,
        int totalPages,
        List<ParsedOrderLine> orders,
        List<String> pageErrors
) {
}