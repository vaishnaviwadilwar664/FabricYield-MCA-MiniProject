package com.fabricyield.ai;

import org.opencv.core.*;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;

public class DefectDetectorCV {

    public static class DetectedDefect {
        public String defectType;
        public int x;
        public int y;
        public int width;
        public int height;

        public DetectedDefect(String defectType, int x, int y, int width, int height) {
            this.defectType = defectType;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    public static class DetectionResult {
        public String processedImagePath;
        public List<DetectedDefect> defects;

        public DetectionResult(String processedImagePath, List<DetectedDefect> defects) {
            this.processedImagePath = processedImagePath;
            this.defects = defects;
        }
    }

    public DetectionResult scanFabricImage(String inputImagePath, String outputImagePath) {
        Mat original = Imgcodecs.imread(inputImagePath);
        if (original.empty()) {
            throw new RuntimeException("Unable to load fabric image from: " + inputImagePath);
        }

        int targetWidth = 640;
        double scale = (double) targetWidth / original.width();
        int targetHeight = (int) Math.round(original.height() * scale);
        Mat resized = new Mat();
        Imgproc.resize(original, resized, new Size(targetWidth, targetHeight));

        // 1. Suppress fine woven yarn grid while keeping holes & stain edges intact
        Mat smooth = new Mat();
        Imgproc.medianBlur(resized, smooth, 5);

        // 2. Large-window LAB background subtraction (removes gradual cloth folds, keeps full stains & holes)
        Mat lab = new Mat();
        Imgproc.cvtColor(smooth, lab, Imgproc.COLOR_BGR2Lab);
        Mat localBg = new Mat();
        Imgproc.GaussianBlur(lab, localBg, new Size(151, 151), 0);

        Mat diffLab = new Mat();
        Core.absdiff(lab, localBg, diffLab);

        List<Mat> channels = new ArrayList<>();
        Core.split(diffLab, channels);
        Mat anomalyMap = new Mat();
        Core.addWeighted(channels.get(0), 1.0, channels.get(1), 1.3, 0.0, anomalyMap);
        Core.addWeighted(anomalyMap, 1.0, channels.get(2), 1.3, 0.0, anomalyMap);

        // 3. Balanced Adaptive Threshold (Mean + 2.4 * StdDev, clamped between 16.0 and 32.0)
        MatOfDouble mean = new MatOfDouble();
        MatOfDouble stdDev = new MatOfDouble();
        Core.meanStdDev(anomalyMap, mean, stdDev);

        double m = mean.get(0, 0)[0];
        double s = stdDev.get(0, 0)[0];
        double dynamicThresh = Math.max(16.0, Math.min(32.0, m + 2.4 * s));

        Mat defectMask = new Mat();
        Imgproc.threshold(anomalyMap, defectMask, dynamicThresh, 255, Imgproc.THRESH_BINARY);

        // 4. Open removes tiny thread specks; 15x15 Close merges speckled stains into ONE solid region
        Mat openKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, new Size(3, 3));
        Mat closeKernel = Imgproc.getStructuringElement(Imgproc.MORPH_ELLIPSE, new Size(15, 15));
        Imgproc.morphologyEx(defectMask, defectMask, Imgproc.MORPH_OPEN, openKernel);
        Imgproc.morphologyEx(defectMask, defectMask, Imgproc.MORPH_CLOSE, closeKernel);

        // 5. Extract clean contours
        List<MatOfPoint> contours = new ArrayList<>();
        Imgproc.findContours(defectMask, contours, new Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);

        Mat gray = new Mat();
        Imgproc.cvtColor(smooth, gray, Imgproc.COLOR_BGR2GRAY);

        // Prepare pure cloth background in grayscale so holes are measured accurately without self-dilution
        Mat bgGray = new Mat();
        Imgproc.cvtColor(localBg, bgGray, Imgproc.COLOR_Lab2BGR);
        Imgproc.cvtColor(bgGray, bgGray, Imgproc.COLOR_BGR2GRAY);

        double imageArea = (double) targetWidth * targetHeight;
        int margin = 4;
        List<Rect> candidateBoxes = new ArrayList<>();

        for (MatOfPoint contour : contours) {
            double area = Imgproc.contourArea(contour);
            if (area >= 55 && area <= imageArea * 0.35) {
                Rect rect = Imgproc.boundingRect(contour);
                // Ignore thin frame border artifacts on image edges
                if ((rect.x <= margin && rect.width < 15) ||
                        (rect.y <= margin && rect.height < 15) ||
                        (rect.x + rect.width >= targetWidth - margin && rect.width < 15) ||
                        (rect.y + rect.height >= targetHeight - margin && rect.height < 15)) {
                    continue;
                }
                candidateBoxes.add(rect);
            }
        }

        // Merge boxes that touch/overlap slightly (padding = 4px)
        List<Rect> finalBoxes = mergeTouchingRects(candidateBoxes, 4);
        finalBoxes.sort((a, b) -> Integer.compare(b.width * b.height, a.width * a.height));
        if (finalBoxes.size() > 12) {
            finalBoxes = finalBoxes.subList(0, 12);
        }

        // 6. Classify each defect using Shape + True Background Contrast + Interior Texture
        List<DetectedDefect> detectedList = new ArrayList<>();
        for (Rect r : finalBoxes) {
            Mat innerGray = new Mat(gray, r);
            Mat cleanBgRoi = new Mat(bgGray, r);

            MatOfDouble innerMean = new MatOfDouble();
            MatOfDouble innerStd = new MatOfDouble();
            Core.meanStdDev(innerGray, innerMean, innerStd);

            double trueContrast = Core.mean(cleanBgRoi).val[0] - innerMean.get(0, 0)[0];
            double textureStd = innerStd.get(0, 0)[0];
            double minIntensity = Core.minMaxLoc(innerGray).minVal;

            int origX = (int) Math.round(r.x / scale);
            int origY = (int) Math.round(r.y / scale);
            int origW = (int) Math.round(r.width / scale);
            int origH = (int) Math.round(r.height / scale);

            double aspectRatio = (double) origW / origH;

            String type;
            if (aspectRatio > 2.4 || aspectRatio < 0.42) {
                type = "Weave Line / Tear";
            } else if ((minIntensity < 48.0 && textureStd < 28.0) || trueContrast > 48.0) {
                // Pitch-dark cavity or sharp deep drop against clean fabric = Fabric Hole
                type = "Fabric Hole";
            } else if (r.width * r.height > 400 || textureStd >= 20.0) {
                // Textured or medium-contrast smudge = Surface Stain
                type = "Surface Stain";
            } else {
                type = "Pinhole / Defect";
            }

            detectedList.add(new DetectedDefect(type, origX, origY, origW, origH));

            Imgproc.rectangle(original, new Point(origX, origY), new Point(origX + origW, origY + origH), new Scalar(0, 0, 255), 3);
            int labelY = (origY > 28) ? (origY - 8) : (origY + origH + 20);
            Imgproc.putText(
                    original,
                    type,
                    new Point(origX, labelY),
                    Imgproc.FONT_HERSHEY_SIMPLEX,
                    0.55,
                    new Scalar(0, 0, 255),
                    2
            );
        }

        Imgcodecs.imwrite(outputImagePath, original);
        return new DetectionResult(outputImagePath, detectedList);
    }

    private List<Rect> mergeTouchingRects(List<Rect> rects, int padding) {
        List<Rect> list = new ArrayList<>(rects);
        boolean merged;
        do {
            merged = false;
            for (int i = 0; i < list.size(); i++) {
                for (int j = i + 1; j < list.size(); j++) {
                    Rect a = list.get(i);
                    Rect b = list.get(j);
                    if (a.x - padding <= b.x + b.width && a.x + a.width + padding >= b.x &&
                            a.y - padding <= b.y + b.height && a.y + a.height + padding >= b.y) {
                        int minX = Math.min(a.x, b.x);
                        int minY = Math.min(a.y, b.y);
                        int maxX = Math.max(a.x + a.width, b.x + b.width);
                        int maxY = Math.max(a.y + a.height, b.y + b.height);
                        list.set(i, new Rect(minX, minY, maxX - minX, maxY - minY));
                        list.remove(j);
                        merged = true;
                        break;
                    }
                }
                if (merged) break;
            }
        } while (merged);
        return list;
    }
}