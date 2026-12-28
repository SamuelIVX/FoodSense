package com.foodsense;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import java.awt.image.BufferedImage;

/** Decode a single preview frame without opening a camera or changing the reader configuration. */
final class BarcodeDecoder {
    private BarcodeDecoder() {}

    static Result decode(MultiFormatReader reader, BufferedImage image) throws NotFoundException {
        var source = new BufferedImageLuminanceSource(image);
        return reader.decode(new BinaryBitmap(new HybridBinarizer(source)));
    }
}
