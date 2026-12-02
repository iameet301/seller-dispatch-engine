package com.meet.dispatch.parser;

import com.meet.dispatch.entity.UploadBatch;
import com.meet.dispatch.exception.BadRequestException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfLabelExtractionService {

    private final List<LabelParser> parsers;

    public PdfLabelExtractionService(List<LabelParser> parsers) {
        this.parsers = parsers;
    }

    public LabelParseResult extract(byte[] pdfBytes, UploadBatch.Marketplace requestedMarketplace) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new BadRequestException("Uploaded PDF file is empty");
        }

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            int totalPages = document.getNumberOfPages();
            if (totalPages == 0) {
                throw new BadRequestException("Uploaded PDF contains zero pages");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            List<String> pageTexts = new ArrayList<>(totalPages);

            for (int page = 1; page <= totalPages; page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                pageTexts.add(stripper.getText(document));
            }

            LabelParser parser = resolveParser(requestedMarketplace, pageTexts.get(0));

            List<ParsedOrderLine> orders = new ArrayList<>();
            List<String> pageErrors = new ArrayList<>();

            for (int i = 0; i < pageTexts.size(); i++) {
                int pageNumber = i + 1;
                List<ParsedOrderLine> pageOrders = parser.parsePage(pageTexts.get(i), pageNumber);
                if (pageOrders.isEmpty()) {
                    pageErrors.add("Page " + pageNumber + ": No SKU line found");
                } else {
                    orders.addAll(pageOrders);
                }
            }

            return new LabelParseResult(parser.getMarketplace(), totalPages, orders, pageErrors);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read PDF file. Please upload a valid shipping label PDF.");
        }
    }

    private LabelParser resolveParser(UploadBatch.Marketplace requestedMarketplace, String firstPageText) {
        if (requestedMarketplace != null) {
            return parsers.stream()
                    .filter(p -> p.getMarketplace() == requestedMarketplace)
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("No parser configured for marketplace: " + requestedMarketplace));
        }

        return parsers.stream()
                .filter(p -> p.supports(firstPageText))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Could not detect marketplace from PDF. Please specify MEESHO or FLIPKART."));
    }
}