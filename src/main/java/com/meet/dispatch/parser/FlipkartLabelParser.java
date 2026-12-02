package com.meet.dispatch.parser;

import com.meet.dispatch.entity.UploadBatch;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class FlipkartLabelParser implements LabelParser {

    private static final Pattern ORDER_ID_PATTERN = Pattern.compile(
            "(?i)(?:Order\\s*ID|Order\\s*No\\.?)\\s*[:\\-]?\\s*([A-Z0-9_\\-]+)"
    );
    private static final Pattern OD_ORDER_PATTERN = Pattern.compile(
            "\\b(OD\\d{10,20})\\b"
    );
    private static final Pattern SKU_PATTERN = Pattern.compile(
            "(?i)SKU\\s*(?:Code|ID)?\\s*[:\\-]?\\s*([A-Z0-9][A-Z0-9_\\-]{1,99})"
    );
    private static final Pattern QTY_PATTERN = Pattern.compile(
            "(?i)(?:Qty|Quantity)\\s*[:\\-]?\\s*(\\d+)"
    );
    private static final Pattern COURIER_PATTERN = Pattern.compile(
            "(?i)(?:Courier|Logistics)[ \\t]*[:\\-][ \\t]*([A-Za-z0-9 ]{2,40})"
    );

    @Override
    public UploadBatch.Marketplace getMarketplace() {
        return UploadBatch.Marketplace.FLIPKART;
    }

    @Override
    public boolean supports(String sampleText) {
        if (sampleText == null || sampleText.isBlank()) {
            return false;
        }
        String lower = sampleText.toLowerCase(Locale.ROOT);
        return lower.contains("flipkart") || lower.contains("ekart") || OD_ORDER_PATTERN.matcher(sampleText).find();
    }

    @Override
    public List<ParsedOrderLine> parsePage(String pageText, int pageNumber) {
        List<ParsedOrderLine> results = new ArrayList<>();
        if (pageText == null || pageText.isBlank()) {
            return results;
        }

        String orderId = extractOrderId(pageText, pageNumber);
        String courier = extractCourier(pageText);

        List<String> skus = extractAll(SKU_PATTERN, pageText);
        List<String> qtys = extractAll(QTY_PATTERN, pageText);

        for (int i = 0; i < skus.size(); i++) {
            String skuCode = skus.get(i).trim().toUpperCase(Locale.ROOT);
            int quantity = 1;
            if (i < qtys.size()) {
                quantity = Math.max(1, Integer.parseInt(qtys.get(i)));
            }
            results.add(new ParsedOrderLine(pageNumber, orderId, skuCode, quantity, courier));
        }

        return results;
    }

    private String extractOrderId(String text, int pageNumber) {
        Matcher odMatcher = OD_ORDER_PATTERN.matcher(text);
        if (odMatcher.find()) {
            return odMatcher.group(1).trim();
        }
        Matcher labeledMatcher = ORDER_ID_PATTERN.matcher(text);
        if (labeledMatcher.find()) {
            return labeledMatcher.group(1).trim();
        }
        return "FLIPKART-PAGE-" + pageNumber;
    }

    private String extractCourier(String text) {
        Matcher matcher = COURIER_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        if (text.toLowerCase(Locale.ROOT).contains("ekart")) {
            return "Ekart Logistics";
        }
        return "UNKNOWN";
    }

    private List<String> extractAll(Pattern pattern, String text) {
        List<String> values = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            values.add(matcher.group(1).trim());
        }
        return values;
    }
}