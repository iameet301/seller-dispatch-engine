package com.meet.dispatch.service;

import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.parser.LabelParseResult;
import com.meet.dispatch.parser.ParsedOrderLine;
import com.meet.dispatch.parser.PdfLabelExtractionService;
import com.meet.dispatch.repository.UploadBatchRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ThermalLabelExportServiceTest {

    @Mock
    private UploadBatchRepository uploadBatchRepository;

    @Mock
    private PdfLabelExtractionService pdfLabelExtractionService;

    @InjectMocks
    private ThermalLabelExportService thermalLabelExportService;

    @Test
    void shouldSortPagesBySkuCodeAndCropToThermalHeight() throws Exception {
        byte[] a4Pdf = createTwoPageA4Pdf("PAGE-ONE-SKU-Z", "PAGE-TWO-SKU-A");

        UploadBatch batch = new UploadBatch();
        batch.setId(7L);
        batch.setFileName("meesho-labels.pdf");
        batch.setMarketplace(UploadBatch.Marketplace.MEESHO);
        batch.setPdfData(a4Pdf);

        LabelParseResult parseResult = new LabelParseResult(
                UploadBatch.Marketplace.MEESHO,
                2,
                List.of(
                        new ParsedOrderLine(1, "ORD-1", "SKU-Z", 1, "Delhivery"),
                        new ParsedOrderLine(2, "ORD-2", "SKU-A", 2, "Shadowfax")
                ),
                List.of()
        );

        when(uploadBatchRepository.findByIdAndSellerId(7L, 1L)).thenReturn(Optional.of(batch));
        when(pdfLabelExtractionService.extract(a4Pdf, UploadBatch.Marketplace.MEESHO)).thenReturn(parseResult);

        ThermalLabelExportService.ThermalPdfFile result =
                thermalLabelExportService.generateSortedThermalLabels(1L, 7L);

        assertEquals("meesho-labels-4x6-sku-sorted.pdf", result.fileName());

        try (PDDocument outDoc = Loader.loadPDF(result.content())) {
            assertEquals(2, outDoc.getNumberOfPages());

            // Verify both A4 pages (842pt) were cropped to 6-inch thermal height (432pt)
            assertEquals(432f, outDoc.getPage(0).getCropBox().getHeight(), 1.0f);
            assertEquals(432f, outDoc.getPage(1).getCropBox().getHeight(), 1.0f);

            // Verify SKU-A moved ahead of SKU-Z
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setStartPage(1);
            stripper.setEndPage(1);
            assertTrue(stripper.getText(outDoc).contains("PAGE-TWO-SKU-A"));

            stripper.setStartPage(2);
            stripper.setEndPage(2);
            assertTrue(stripper.getText(outDoc).contains("PAGE-ONE-SKU-Z"));
        }
    }

    private byte[] createTwoPageA4Pdf(String page1Text, String page2Text) throws Exception {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            for (String text : List.of(page1Text, page2Text)) {
                PDPage page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.beginText();
                    cs.setFont(font, 12);
                    cs.newLineAtOffset(50, 750);
                    cs.showText(text);
                    cs.endText();
                }
            }
            doc.save(baos);
            return baos.toByteArray();
        }
    }
}