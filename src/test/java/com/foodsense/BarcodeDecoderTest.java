package com.foodsense;

import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BarcodeDecoderTest {
    private final MultiFormatReader reader = new MultiFormatReader();

    @Test
    void readsCleanRetailLabelsAtTwoWidths() throws Exception {
        for (int width : new int[]{240, 480}) {
            checkLabel(BarcodeFormat.EAN_13, "5901234123457", width);
            checkLabel(BarcodeFormat.UPC_A, "036000291452", width);
        }
    }

    private void checkLabel(BarcodeFormat format, String digits, int width) throws Exception {
        var bits = new MultiFormatWriter().encode(digits, format, width, 100);
        Result result = BarcodeDecoder.decode(reader, MatrixToImageWriter.toBufferedImage(bits));
        assertEquals(digits, result.getText());
        assertEquals(format, result.getBarcodeFormat());
        assertTrue(result.getResultPoints().length >= 2);
        bits.rotate180();
        assertEquals(digits, BarcodeDecoder.decode(reader, MatrixToImageWriter.toBufferedImage(bits)).getText());
    }

    @Test
    void ignoresBlankFrames() {
        var frame = new BufferedImage(320, 120, BufferedImage.TYPE_INT_RGB);
        assertThrows(NotFoundException.class, () -> BarcodeDecoder.decode(reader, frame));
    }
}
