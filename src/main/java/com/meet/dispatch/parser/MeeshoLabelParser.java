package com.meet.dispatch.parser;

import com.meet.dispatch.entity.UploadBatch;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MeeshoLabelParser implements LabelParser {

    private static final Pattern ORDER_ID_PATTERN = Pattern.compile(
            "(?i)(?:Sub\\s*Order\\s*No\\.?|Order\\s*(?:No\\.?|ID))\\s*[:\\-]?\\s*([A-Z0-9_\\-]+)"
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

    private static final List<String> KNOWN_COURIERS = List.of(
            "Valmo", "Delhivery", "Shadowfax", "Xpressbees", "Ecom Express", "Blue Dart"
    );

    @Override
    public UploadBatch.Marketplace getMarketplace() {
        return UploadBatch.Marketplace.MEESHO;
    }

    @Override
    public boolean supports(String sampleText) {
        if (sampleText == null || sampleText.isBlank()) {
            return false;
        }
        String lower = sampleText.toLowerCase(Locale.ROOT);
        return lower.contains("meesho") || lower.contains("sub order no");
    }

    @Override
    public List<ParsedOrderLine> parsePage(String pageText, int pageNumber) {
        List<ParsedOrderLine> results = new ArrayList<>();
        if (pageText == null || pageText.isBlank()) {
            return results;
        }

        String orderId = extractFirst(ORDER_ID_PATTERN, pageText, "MEESHO-PAGE-" + pageNumber);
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

    private String extractCourier(String text) {
        Matcher matcher = COURIER_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String courier : KNOWN_COURIERS) {
            if (lower.contains(courier.toLowerCase(Locale.ROOT))) {
                return courier;
            }
        }
        return "UNKNOWN";
    }

    private String extractFirst(Pattern pattern, String text, String fallback) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1).trim() : fallback;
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