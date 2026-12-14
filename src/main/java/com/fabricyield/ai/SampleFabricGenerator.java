package com.fabricyield.ai;

import org.opencv.core.*;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import nu.pattern.OpenCV;

import java.io.File;
import java.util.Random;

public class SampleFabricGenerator {

    public static void main(String[] args) {
        OpenCV.loadLocally();
        String outDir = "final_demo_fabrics";
        new File(outDir).mkdirs();

        // =========================================================================
        // 3 NORMAL SAMPLES WITH REALISTIC CLOTH FOLDS / SILVATTE (0 Defects -> Grade A)
        // Proves CLAHE + Adaptive Thresholding ignore wrinkles & uneven shadows!
        // =========================================================================

        // 1. Cream Cotton Plain Weave with Soft Folds (Silvatte) -> Grade A
        Mat img1 = createTexturedFabric(640, 440, new Scalar(218, 228, 236), new Scalar(204, 214, 222), "PLAIN", true);
        Imgcodecs.imwrite(outDir + "/01_Cotton_Cream_Folded_Normal_GradeA.png", img1);

        // 2. Sky Blue Polyester Micro-Knit with Diagonal Drape Folds -> Grade A
        Mat img2 = createTexturedFabric(640, 440, new Scalar(215, 175, 125), new Scalar(198, 158, 110), "KNIT", true);
        Imgcodecs.imwrite(outDir + "/02_Polyester_SkyBlue_Silvatte_Normal_GradeA.png", img2);

        // 3. Champagne Silk Satin Weave with Gentle Ripple Folds -> Grade A
        Mat img3 = createTexturedFabric(640, 440, new Scalar(195, 222, 242), new Scalar(182, 208, 228), "SATIN", true);
        Imgcodecs.imwrite(outDir + "/03_Silk_Champagne_Folded_Normal_GradeA.png", img3);

        // =========================================================================
        // 4 MODERATE DEFECT SAMPLES (1 to 4 Defects -> Grade B)
        // Sizes calibrated (> 400 px) to match DefectDetectorCV real-world thresholds
        // =========================================================================

        // 4. Sage Green Cotton (Plain Weave + Folds) with 2 Defects (Hole + Oil Stain) -> Grade B
        Mat img4 = createTexturedFabric(640, 440, new Scalar(155, 185, 150), new Scalar(140, 170, 135), "PLAIN", true);
        drawPinhole(img4, 180, 150, 16);
        drawOilStain(img4, 430, 270, 48, 32, 18);
        Imgcodecs.imwrite(outDir + "/04_Cotton_SageGreen_2Defects_GradeB.png", img4);

        // 5. Coral Red Polyester (Knit Texture + Folds) with 3 Defects (Tears + Pinhole) -> Grade B
        Mat img5 = createTexturedFabric(640, 440, new Scalar(110, 105, 215), new Scalar(95, 90, 195), "KNIT", true);
        drawWeaveTear(img5, 140, 120, 85, 14);
        drawPinhole(img5, 340, 220, 17);
        drawWeaveTear(img5, 450, 320, 75, 13);
        Imgcodecs.imwrite(outDir + "/05_Polyester_CoralRed_3Defects_GradeB.png", img5);

        // 6. Indigo Denim (Diagonal Twill Weave + Folds) with 2 Defects (Large Stain + Rip) -> Grade B
        Mat img6 = createTexturedFabric(640, 440, new Scalar(135, 88, 62), new Scalar(112, 68, 45), "TWILL", true);
        drawOilStain(img6, 230, 210, 52, 34, -15);
        drawWeaveTear(img6, 440, 140, 90, 16);
        Imgcodecs.imwrite(outDir + "/06_Denim_IndigoTwill_2Defects_GradeB.png", img6);

        // 7. Mustard Yellow Cotton (Plain Weave + Folds) with 4 Defects -> Grade B
        Mat img7 = createTexturedFabric(640, 440, new Scalar(95, 195, 230), new Scalar(80, 178, 212), "PLAIN", true);
        drawPinhole(img7, 130, 110, 15);
        drawPinhole(img7, 280, 310, 16);
        drawOilStain(img7, 460, 160, 42, 28, 25);
        drawWeaveTear(img7, 360, 100, 70, 13);
        Imgcodecs.imwrite(outDir + "/07_Cotton_Mustard_4Defects_GradeB.png", img7);

        // =========================================================================
        // 3 SEVERE DEFECT SAMPLES (5+ Defects -> Grade C)
        // =========================================================================

        // 8. Charcoal Grey Polyester (Knit + Folds) with 6 Defects -> Grade C
        Mat img8 = createTexturedFabric(640, 440, new Scalar(95, 92, 90), new Scalar(78, 75, 73), "KNIT", true);
        drawPinhole(img8, 110, 100, 16);
        drawPinhole(img8, 240, 180, 18);
        drawOilStain(img8, 420, 120, 45, 28, 10);
        drawWeaveTear(img8, 150, 320, 80, 14);
        drawPinhole(img8, 360, 310, 16);
        drawOilStain(img8, 520, 290, 44, 30, -20);
        Imgcodecs.imwrite(outDir + "/08_Polyester_Charcoal_6Defects_GradeC.png", img8);

        // 9. Lavender Silk (Satin Weave + Folds) with 5 Defects -> Grade C
        Mat img9 = createTexturedFabric(640, 440, new Scalar(218, 182, 198), new Scalar(202, 166, 182), "SATIN", true);
        drawOilStain(img9, 160, 140, 46, 30, 12);
        drawPinhole(img9, 330, 110, 16);
        drawWeaveTear(img9, 460, 210, 82, 14);
        drawPinhole(img9, 210, 310, 17);
        drawOilStain(img9, 430, 330, 48, 28, -10);
        Imgcodecs.imwrite(outDir + "/09_Silk_Lavender_5Defects_GradeC.png", img9);

        // 10. Teal Cotton (Plain Weave + Folds) with 7 Defects -> Grade C
        Mat img10 = createTexturedFabric(640, 440, new Scalar(152, 148, 72), new Scalar(134, 130, 58), "PLAIN", true);
        Random rand = new Random(42);
        int[][] coords = {{110, 95}, {260, 110}, {450, 95}, {160, 230}, {350, 220}, {510, 240}, {280, 340}};
        for (int i = 0; i < coords.length; i++) {
            int cx = coords[i][0];
            int cy = coords[i][1];
            if (i % 3 == 0) {
                drawPinhole(img10, cx, cy, 16 + rand.nextInt(3));
            } else if (i % 3 == 1) {
                drawOilStain(img10, cx, cy, 42, 26, 15);
            } else {
                drawWeaveTear(img10, cx - 35, cy, 74, 14);
            }
        }
        Imgcodecs.imwrite(outDir + "/10_Cotton_Teal_7Defects_GradeC.png", img10);

        System.out.println("Successfully generated 10 finalized fabric photos in: " + new File(outDir).getAbsolutePath());
    }

    private static Mat createTexturedFabric(int w, int h, Scalar baseColor, Scalar threadColor, String weaveType, boolean addFolds) {
        Mat mat = new Mat(h, w, CvType.CV_8UC3, baseColor);

        // 1. Draw realistic textile weave texture
        if ("PLAIN".equals(weaveType)) {
            for (int y = 0; y < h; y += 4) {
                Imgproc.line(mat, new Point(0, y), new Point(w, y), threadColor, 1);
            }
            for (int x = 0; x < w; x += 4) {
                Imgproc.line(mat, new Point(x, 0), new Point(x, h), threadColor, 1);
            }
        } else if ("TWILL".equals(weaveType)) {
            for (int y = 0; y < h; y += 4) {
                Imgproc.line(mat, new Point(0, y), new Point(w, y), threadColor, 1);
            }
            for (int d = -h; d < w; d += 5) {
                Imgproc.line(mat, new Point(d, 0), new Point(d + h, h), threadColor, 1);
            }
        } else if ("KNIT".equals(weaveType)) {
            for (int y = 0; y < h; y += 5) {
                for (int x = 0; x < w; x += 6) {
                    Imgproc.line(mat, new Point(x, y), new Point(x + 3, y + 3), threadColor, 1);
                    Imgproc.line(mat, new Point(x + 3, y + 3), new Point(x + 6, y), threadColor, 1);
                }
            }
        } else if ("SATIN".equals(weaveType)) {
            for (int y = 0; y < h; y += 6) {
                Imgproc.line(mat, new Point(0, y), new Point(w, y), threadColor, 1);
            }
        }

        // 2. Add smooth cloth folds / wrinkles (silvatte) using sinusoidal shading
        // Smooth illumination waves simulate real draped fabric folds without sharp defect edges
        if (addFolds) {
            byte[] data = new byte[w * h * 3];
            mat.get(0, 0, data);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double wave1 = Math.sin((x * 0.022) + (y * 0.012)) * 16.0;
                    double wave2 = Math.cos((x * 0.010) - (y * 0.018)) * 10.0;
                    int shade = (int) (wave1 + wave2);

                    int idx = (y * w + x) * 3;
                    for (int c = 0; c < 3; c++) {
                        int val = (data[idx + c] & 0xFF) + shade;
                        data[idx + c] = (byte) Math.max(0, Math.min(255, val));
                    }
                }
            }
            mat.put(0, 0, data);
        }

        return mat;
    }

    private static void drawPinhole(Mat img, int cx, int cy, int radius) {
        // Soft frayed rim + dark inner puncture hole
        Imgproc.circle(img, new Point(cx, cy), radius + 2, new Scalar(55, 52, 50), -1);
        Imgproc.circle(img, new Point(cx, cy), radius, new Scalar(22, 20, 20), -1);
    }

    private static void drawOilStain(Mat img, int cx, int cy, int rx, int ry, double angle) {
        // Diffuse outer stain halo + darker center grease patch
        Imgproc.ellipse(img, new Point(cx, cy), new Size(rx, ry), angle, 0, 360, new Scalar(48, 45, 42), -1);
        Imgproc.ellipse(img, new Point(cx, cy), new Size(rx * 0.65, ry * 0.65), angle, 0, 360, new Scalar(32, 30, 28), -1);
    }

    private static void drawWeaveTear(Mat img, int x, int y, int width, int height) {
        // Elongated horizontal slit / broken yarn tear
        Imgproc.rectangle(img, new Point(x, y), new Point(x + width, y + height), new Scalar(20, 18, 18), -1);
    }
}