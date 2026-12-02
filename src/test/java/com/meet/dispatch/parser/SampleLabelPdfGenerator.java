package com.meet.dispatch.parser;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class SampleLabelPdfGenerator {

    public static void main(String[] args) throws IOException {
        Path outputDir = Paths.get("sample-pdfs");
        Files.createDirectories(outputDir);

        Path meeshoPdf = outputDir.resolve("sample-meesho-labels.pdf");
        createPdf(meeshoPdf,
                """
                MEESHO SHIPPING LABEL
                Customer Address: Demo Buyer 1, Pune, Maharashtra - 411001
                Courier: Valmo
                Sub Order No: 210934877289_1
                SKU: RED-KURTI-M
                Size: M | Color: Red
                Qty: 2
                --- Fold Here ---
                TAX INVOICE - Original For Recipient
                """,
                """
                MEESHO SHIPPING LABEL
                Customer Address: Demo Buyer 2, Ahmedabad, Gujarat - 380001
                Courier: Xpressbees
                Sub Order No: 210934877290_1
                SKU: BLUE-BAG-S
                Size: Free Size | Color: Blue
                Qty: 3
                --- Fold Here ---
                TAX INVOICE - Original For Recipient
                """,
                """
                MEESHO SHIPPING LABEL
                Customer Address: Demo Buyer 3, Mumbai, Maharashtra - 400001
                Courier: Delhivery
                Sub Order No: 210934877291_1
                SKU: RED-KURTI-M
                Size: M | Color: Red
                Qty: 1
                --- Fold Here ---
                TAX INVOICE - Original For Recipient
                """
        );

        Path flipkartPdf = outputDir.resolve("sample-flipkart-labels.pdf");
        createPdf(flipkartPdf,
                """
                Flipkart Shipping Label
                Courier: Ekart Logistics
                Delivery Address: Demo Customer A, Pune - 411014
                Order ID: OD43210987654321
                SKU: BLK-WATCH-01
                Qty: 2
                --- TAX INVOICE ---
                """,
                """
                Flipkart Shipping Label
                Courier: Ekart Logistics
                Delivery Address: Demo Customer B, Surat - 395007
                Order ID: OD43210987654322
                SKU: RED-KURTI-M
                Qty: 4
                --- TAX INVOICE ---
                """
        );

        System.out.println("Created: " + meeshoPdf.toAbsolutePath());
        System.out.println("Created: " + flipkartPdf.toAbsolutePath());
    }

    private static void createPdf(Path filePath, String... pages) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            for (String content : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);

                try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                    stream.beginText();
                    stream.setFont(font, 11);
                    stream.setLeading(18f);
                    stream.newLineAtOffset(50, 720);
                    for (String line : content.split("\\R")) {
                        stream.showText(line);
                        stream.newLine();
                    }
                    stream.endText();
                }
            }
            doc.save(filePath.toFile());
        }
    }
}