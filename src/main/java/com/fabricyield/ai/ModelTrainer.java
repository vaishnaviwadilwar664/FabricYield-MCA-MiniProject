package com.fabricyield.ai;

import weka.classifiers.Evaluation;
import weka.classifiers.trees.RandomForest;
import weka.core.Instances;
import weka.core.SerializationHelper;
import weka.core.converters.CSVLoader;

import java.io.File;
import java.io.FileWriter;
import java.util.Random;

public class ModelTrainer {

    public static void main(String[] args) {
        try {
            // 1. Generate realistic 300-row textile scrap dataset
            String csvPath = "ml_training/fabric_scrap_dataset.csv";
            generateDataset(csvPath, 300);
            System.out.println("Dataset generated at: " + csvPath);

            // 2. Load CSV into Weka Instances
            CSVLoader loader = new CSVLoader();
            loader.setSource(new File(csvPath));
            Instances data = loader.getDataSet();
            data.setClassIndex(data.numAttributes() - 1); // Target: scrap_percentage

            // 3. Train RandomForest Regression Model
            RandomForest model = new RandomForest();
            model.setNumIterations(100);
            model.buildClassifier(data);

            // 4. Evaluate accuracy (10-fold cross-validation)
            Evaluation eval = new Evaluation(data);
            eval.crossValidateModel(model, data, 10, new Random(42));
            System.out.printf("Model Trained! RMSE: %.2f%% | MAE: %.2f%%\n",
                    eval.rootMeanSquaredError(), eval.meanAbsoluteError());

            // 5. Save trained model to BOTH ml_training/ and src/main/resources/models/
            SerializationHelper.write("ml_training/scrap_model.model", model);
            SerializationHelper.write("src/main/resources/models/scrap_model.model", model);
            System.out.println("Saved trained model to: src/main/resources/models/scrap_model.model");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void generateDataset(String filePath, int rows) throws Exception {
        String[] types = {"Cotton", "Denim", "Polyester", "Silk"};
        Random rand = new Random(42);

        try (FileWriter writer = new FileWriter(filePath)) {
            writer.write("fabric_type,gsm,width_inches,length_meters,defect_count,scrap_percentage\n");

            for (int i = 0; i < rows; i++) {
                String type = types[rand.nextInt(types.length)];
                int gsm = switch (type) {
                    case "Silk" -> 80 + rand.nextInt(41);
                    case "Polyester" -> 120 + rand.nextInt(61);
                    case "Cotton" -> 150 + rand.nextInt(91);
                    default -> 280 + rand.nextInt(121);
                };

                double width = 44 + rand.nextInt(21);
                double length = 50 + rand.nextInt(151);
                int defects = rand.nextInt(11);

                double baseWaste = switch (type) {
                    case "Silk" -> 2.8;
                    case "Denim" -> 2.2;
                    case "Cotton" -> 1.8;
                    default -> 1.5;
                };
                double defectImpact = defects * (1.85 + (100.0 / length));
                double noise = (rand.nextDouble() - 0.5) * 0.8;
                double scrapPct = Math.max(0.8, Math.min(45.0, baseWaste + defectImpact + noise));

                writer.write(String.format("%s,%d,%.1f,%.1f,%d,%.2f\n",
                        type, gsm, width, length, defects, scrapPct));
            }
        }
    }
}