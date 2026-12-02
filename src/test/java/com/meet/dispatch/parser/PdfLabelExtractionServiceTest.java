package com.meet.dispatch.parser;

import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.exception.BadRequestException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PdfLabelExtractionServiceTest {

    private PdfLabelExtractionService extractionService;

    @BeforeEach
    void setUp() {
        extractionService = new PdfLabelExtractionService(List.of(
                new MeeshoLabelParser(),
                new FlipkartLabelParser()
        ));
    }

    @Test
    void shouldParseMultiPageMeeshoLabelPdf() throws IOException {
        byte[] pdfBytes = buildPdf(
                "MEESHO SHIPPING LABEL\nCourier: Valmo\nSub Order No: 123456789_1\nSKU: red-kurti-m\nQty: 2",
                "MEESHO SHIPPING LABEL\nCourier: Delhivery\nSub Order No: 987654321_1\nSKU: BLUE-BAG-S\nQty: 3"
        );

        LabelParseResult result = extractionService.extract(pdfBytes, null);

        assertEquals(UploadBatch.Marketplace.MEESHO, result.marketplace());
        assertEquals(2, result.totalPages());
        assertTrue(result.pageErrors().isEmpty());
        assertEquals(2, result.orders().size());

        ParsedOrderLine first = result.orders().get(0);
        assertEquals("123456789_1", first.orderId());
        assertEquals("RED-KURTI-M", first.skuCode());
        assertEquals(2, first.quantity());
        assertEquals("Valmo", first.courier());

        ParsedOrderLine second = result.orders().get(1);
        assertEquals("987654321_1", second.orderId());
        assertEquals("BLUE-BAG-S", second.skuCode());
        assertEquals(3, second.quantity());
        assertEquals("Delhivery", second.courier());
    }

    @Test
    void shouldAutoDetectAndParseFlipkartLabelPdf() throws IOException {
        byte[] pdfBytes = buildPdf(
                "Flipkart Shipping Label\nEkart Logistics\nOrder ID: OD43210987654321\nSKU: BLK-WATCH-01\nQty: 4"
        );

        LabelParseResult result = extractionService.extract(pdfBytes, null);

        assertEquals(UploadBatch.Marketplace.FLIPKART, result.marketplace());
        assertEquals(1, result.totalPages());
        assertEquals(1, result.orders().size());

        ParsedOrderLine order = result.orders().get(0);
        assertEquals("OD43210987654321", order.orderId());
        assertEquals("BLK-WATCH-01", order.skuCode());
        assertEquals(4, order.quantity());
        assertEquals("Ekart Logistics", order.courier());
    }

    @Test
    void shouldRecordPageErrorWhenPageHasNoSku() throws IOException {
        byte[] pdfBytes = buildPdf(
                "MEESHO SHIPPING LABEL\nCourier: Shadowfax\nSub Order No: 555001_1\nSKU: RED-KURTI-M\nQty: 1",
                "MEESHO TAX INVOICE SUMMARY ONLY - NO PRODUCT SKU"
        );

        LabelParseResult result = extractionService.extract(pdfBytes, UploadBatch.Marketplace.MEESHO);

        assertEquals(2, result.totalPages());
        assertEquals(1, result.orders().size());
        assertEquals(1, result.pageErrors().size());
        assertTrue(result.pageErrors().get(0).contains("Page 2"));
    }

    @Test
    void shouldRejectInvalidPdfBytes() {
        byte[] garbage = "not a real pdf".getBytes(StandardCharsets.UTF_8);

        assertThrows(BadRequestException.class, () -> extractionService.extract(garbage, null));
    }

    private byte[] buildPdf(String... pages) throws IOException {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            for (String content : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);

                try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                    stream.beginText();
                    stream.setFont(font, 11);
                    stream.setLeading(16f);
                    stream.newLineAtOffset(50, 720);
                    for (String line : content.split("\\R")) {
                        stream.showText(line);
                        stream.newLine();
                    }
                    stream.endText();
                }
            }

            doc.save(out);
            return out.toByteArray();
        }
    }
}