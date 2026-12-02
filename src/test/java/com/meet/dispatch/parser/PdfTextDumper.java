package com.meet.dispatch.parser;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class PdfTextDumper {

    private static final List<String> SAMPLE_PDF_PATHS = List.of(
            "sample-pdfs/sample-meesho-labels.pdf",
            "sample-pdfs/sample-flipkart-labels.pdf"
    );

    public static void main(String[] args) throws Exception {
        PdfLabelExtractionService service = new PdfLabelExtractionService(List.of(
                new MeeshoLabelParser(),
                new FlipkartLabelParser()
        ));

        for (String relativePath : SAMPLE_PDF_PATHS) {
            Path pdfPath = Paths.get(relativePath);
            System.out.println("==========================================");
            System.out.println("TESTING FILE: " + pdfPath.toAbsolutePath());

            if (!Files.exists(pdfPath)) {
                System.out.println("File not found! Run SampleLabelPdfGenerator first.");
                continue;
            }

            try (PDDocument doc = Loader.loadPDF(pdfPath.toFile())) {
                PDFTextStripper stripper = new PDFTextStripper();
                stripper.setSortByPosition(true);
                stripper.setStartPage(1);
                stripper.setEndPage(1);
                System.out.println("--- Page 1 Raw Text ---");
                System.out.println(stripper.getText(doc).trim());
            }

            LabelParseResult result = service.extract(Files.readAllBytes(pdfPath), null);
            System.out.println("--- Parsed Result ---");
            System.out.println("Marketplace : " + result.marketplace());
            System.out.println("Total Pages : " + result.totalPages());
            for (ParsedOrderLine line : result.orders()) {
                System.out.println("  -> " + line);
            }
            System.out.println("Page Errors : " + result.pageErrors());
        }
    }
}