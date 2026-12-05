package com.example.stark_vms_server.service.document;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Writer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PdfPageService {

    private static final float OCR_DPI = 300;
    private static final long MAX_RENDERED_PIXELS = 12_000_000L;
    private static final int MAX_PAGE_TEXT_CHARACTERS = 200_000;

    public String extractText(PDDocument document, int pageNumber)
            throws IOException {

        checkPageNumber(document, pageNumber);

        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(pageNumber);
        stripper.setEndPage(pageNumber);
        stripper.setSortByPosition(true);

        BoundedTextWriter writer =
                new BoundedTextWriter(MAX_PAGE_TEXT_CHARACTERS);

        stripper.writeText(document, writer);

        return writer.text().strip();
    }

    public BufferedImage renderForOcr(
            PDDocument document, int pageNumber
    ) throws IOException {

        checkPageNumber(document, pageNumber);

        PDRectangle bounds =
                document.getPage(pageNumber - 1).getCropBox();

        double scale = OCR_DPI / 72.0;
        double width = Math.ceil(bounds.getWidth() * scale);
        double height = Math.ceil(bounds.getHeight() * scale);

        if (!Double.isFinite(width)
                || !Double.isFinite(height)
                || width < 1
                || height < 1) {
            throw invalid("The PDF page dimensions are invalid.");
        }

        if (width * height > MAX_RENDERED_PIXELS) {
            throw invalid(
                    "The PDF page is too large to render for OCR."
            );
        }

        PDFRenderer renderer = new PDFRenderer(document);
        renderer.setSubsamplingAllowed(true);

        return renderer.renderImageWithDPI(
                pageNumber - 1,
                OCR_DPI,
                ImageType.GRAY
        );
    }

    private void checkPageNumber(
            PDDocument document, int pageNumber
    ) {
        if (pageNumber < 1
                || pageNumber > document.getNumberOfPages()) {
            throw new IllegalArgumentException(
                    "The requested PDF page does not exist."
            );
        }
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_CONTENT, message
        );
    }

    private static final class BoundedTextWriter extends Writer {

        private final int limit;
        private final StringBuilder content = new StringBuilder();

        private BoundedTextWriter(int limit) {
            this.limit = limit;
        }

        @Override
        public void write(char[] characters, int offset, int length) {
            if (length > limit - content.length()) {
                throw invalid(
                        "The PDF page contains too much text."
                );
            }

            content.append(characters, offset, length);
        }

        @Override
        public void flush() {
            // Text is already held in the StringBuilder.
        }

        @Override
        public void close() {
            // This writer owns no external resources.
        }

        private String text() {
            return content.toString();
        }
    }
}