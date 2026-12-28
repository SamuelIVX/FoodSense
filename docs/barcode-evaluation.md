# Barcode frame checks

Run `mvn -Djavacpp.platform.host -Dtest=BarcodeDecoderTest test` without a
webcam. The test passes generated images to the same ZXing reader and hybrid
binarizer used by the preview loop.

| Input | Widths in pixels | Orientations | Observed result |
| --- | --- | --- | --- |
| EAN-13 | 240 and 480 | upright and 180° | Four exact matches |
| UPC-A | 240 and 480 | upright and 180° | Four exact matches |
| Black frame | 320 | upright | No detection |

The upright fixtures also check the reported format and points used by the
preview overlay. Synthetic frames do not measure camera latency, focus, glare,
skew or real-world recognition rates. The camera and product lookup stay outside
this test.
