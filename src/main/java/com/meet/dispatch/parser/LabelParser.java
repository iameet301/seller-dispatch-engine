package com.meet.dispatch.parser;

import com.meet.dispatch.entity.UploadBatch;
import java.util.List;

public interface LabelParser {

    UploadBatch.Marketplace getMarketplace();

    boolean supports(String sampleText);

    List<ParsedOrderLine> parsePage(String pageText, int pageNumber);
}