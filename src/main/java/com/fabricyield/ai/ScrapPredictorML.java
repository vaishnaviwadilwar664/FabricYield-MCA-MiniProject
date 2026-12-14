package com.fabricyield.ai;

import org.apache.commons.math3.util.Precision;
import weka.classifiers.Classifier;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instances;
import weka.core.SerializationHelper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;

public class ScrapPredictorML {

    public static class PredictionOutput {
        public double scrapPercentage;
        public double financialLossInr;

        public PredictionOutput(double scrapPercentage, double financialLossInr) {
            this.scrapPercentage = scrapPercentage;
            this.financialLossInr = financialLossInr;
        }
    }

    private final Classifier rfModel;
    private final Instances datasetHeader;

    public ScrapPredictorML() throws Exception {
        InputStream modelStream = getClass().getResourceAsStream("/models/scrap_model.model");
        if (modelStream == null) {
            throw new RuntimeException("Trained Weka model not found at /models/scrap_model.model");
        }
        this.rfModel = (Classifier) SerializationHelper.read(modelStream);

        ArrayList<Attribute> attributes = new ArrayList<>();
        attributes.add(new Attribute("fabric_type", Arrays.asList("Cotton", "Denim", "Polyester", "Silk")));
        attributes.add(new Attribute("gsm"));
        attributes.add(new Attribute("width_inches"));
        attributes.add(new Attribute("length_meters"));
        attributes.add(new Attribute("defect_count"));
        attributes.add(new Attribute("scrap_pct"));

        this.datasetHeader = new Instances("FabricScrapHeader", attributes, 0);
        this.datasetHeader.setClassIndex(5);
    }

    public PredictionOutput predictScrapAndLoss(String fabricType, int gsm, double widthInches,
                                                double lengthMeters, int defectCount, double costPerMeter) throws Exception {
        // 1. Clean Fabric Rule: 0 defects = 0.0% Scrap and ₹0.0 Loss
        if (defectCount <= 0) {
            return new PredictionOutput(0.0, 0.0);
        }

        // 2. Defective Fabric: Predict Scrap % using Weka RandomForest Regression
        DenseInstance instance = new DenseInstance(6);
        instance.setDataset(datasetHeader);
        instance.setValue(0, fabricType);
        instance.setValue(1, gsm);
        instance.setValue(2, widthInches);
        instance.setValue(3, lengthMeters);
        instance.setValue(4, defectCount);

        double rawScrapPct = rfModel.classifyInstance(instance);
        double clampedScrap = Math.max(0.5, Math.min(95.0, rawScrapPct));
        double roundedScrap = Precision.round(clampedScrap, 2);

        double totalRollValue = lengthMeters * costPerMeter;
        double lossInr = Precision.round(totalRollValue * (roundedScrap / 100.0), 2);

        return new PredictionOutput(roundedScrap, lossInr);
    }
}