package com.fabricyield.controller;

import com.fabricyield.ai.DefectDetectorCV;
import com.fabricyield.ai.DefectDetectorCV.DetectionResult;
import com.fabricyield.ai.ScrapPredictorML;
import com.fabricyield.ai.ScrapPredictorML.PredictionOutput;
import com.fabricyield.dao.InspectionDAO;
import com.fabricyield.model.InspectionRecord;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.util.List;

public class DashboardController {

    // Navigation Controls & Pages
    @FXML private Button navScannerBtn, navHistoryBtn, navSpecsBtn;
    @FXML private HBox scannerPage;
    @FXML private VBox historyPage, specsPage;

    // Header & Scanner Inputs
    @FXML private Label operatorLabel;
    @FXML private TextField rollCodeField, gsmField, widthField, lengthField, costField;
    @FXML private ComboBox<String> fabricTypeCombo;
    @FXML private Label selectedFileLabel, statusLabel;
    @FXML private Button scanBtn;
    @FXML private ProgressIndicator progressIndicator;
    @FXML private ImageView fabricImageView;

    // KPI Labels
    @FXML private Label defectCountLabel, gradeLabel, scrapPctLabel, lossAmountLabel;

    // MySQL History Table
    @FXML private TableView<InspectionRecord> historyTable;
    @FXML private TableColumn<InspectionRecord, String> colRollCode, colType, colGrade;
    @FXML private TableColumn<InspectionRecord, Integer> colGsm, colDefects;
    @FXML private TableColumn<InspectionRecord, Double> colLength, colScrap, colLoss;

    private int currentUserId = 1;
    private File selectedImageFile;

    private final DefectDetectorCV cvEngine = new DefectDetectorCV();
    private final InspectionDAO inspectionDAO = new InspectionDAO();
    private ScrapPredictorML mlEngine;

    @FXML
    public void initialize() {
        fabricTypeCombo.setItems(FXCollections.observableArrayList("Cotton", "Denim", "Polyester", "Silk"));
        fabricTypeCombo.getSelectionModel().selectFirst();
        rollCodeField.setText("ROLL-" + (System.currentTimeMillis() % 10000));

        colRollCode.setCellValueFactory(new PropertyValueFactory<>("rollCode"));
        colType.setCellValueFactory(new PropertyValueFactory<>("fabricType"));
        colGsm.setCellValueFactory(new PropertyValueFactory<>("gsm"));
        colLength.setCellValueFactory(new PropertyValueFactory<>("lengthMeters"));
        colDefects.setCellValueFactory(new PropertyValueFactory<>("totalDefects"));
        colGrade.setCellValueFactory(new PropertyValueFactory<>("rollGrade"));
        colScrap.setCellValueFactory(new PropertyValueFactory<>("predictedScrapPct"));
        colLoss.setCellValueFactory(new PropertyValueFactory<>("estimatedLossAmount"));

        try {
            mlEngine = new ScrapPredictorML();
        } catch (Exception e) {
            statusLabel.setText("Error loading Weka model: " + e.getMessage());
        }

        refreshHistoryTable();
        showScannerPage();
    }

    public void initSession(int userId, String username) {
        this.currentUserId = userId;
        operatorLabel.setText("Operator: " + username.toUpperCase());
    }

    // --- 3-Page Navigation Handlers ---
    @FXML
    public void showScannerPage() {
        scannerPage.setVisible(true);
        historyPage.setVisible(false);
        specsPage.setVisible(false);
        setActiveNav(navScannerBtn);
    }

    @FXML
    public void showHistoryPage() {
        scannerPage.setVisible(false);
        historyPage.setVisible(true);
        specsPage.setVisible(false);
        setActiveNav(navHistoryBtn);
        refreshHistoryTable();
    }

    @FXML
    public void showSpecsPage() {
        scannerPage.setVisible(false);
        historyPage.setVisible(false);
        specsPage.setVisible(true);
        setActiveNav(navSpecsBtn);
    }

    private void setActiveNav(Button activeBtn) {
        navScannerBtn.getStyleClass().remove("nav-btn-active");
        navHistoryBtn.getStyleClass().remove("nav-btn-active");
        navSpecsBtn.getStyleClass().remove("nav-btn-active");
        if (!activeBtn.getStyleClass().contains("nav-btn-active")) {
            activeBtn.getStyleClass().add("nav-btn-active");
        }
    }

    @FXML
    public void handleRefreshTable() {
        refreshHistoryTable();
    }

    @FXML
    public void handleUploadImage() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select Fabric Roll Image");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.bmp")
        );
        File file = chooser.showOpenDialog(scanBtn.getScene().getWindow());
        if (file != null) {
            selectedImageFile = file;
            selectedFileLabel.setText(file.getName());
            fabricImageView.setImage(new Image(file.toURI().toString()));
            statusLabel.setText("Image loaded. Ready for AI inspection.");
        }
    }

    @FXML
    public void handleRunInspection() {
        if (selectedImageFile == null) {
            showAlert("Missing Image", "Please upload a fabric image first.");
            return;
        }

        try {
            String rollCode = rollCodeField.getText().trim();
            String fabricType = fabricTypeCombo.getValue();
            int gsm = Integer.parseInt(gsmField.getText().trim());
            double width = Double.parseDouble(widthField.getText().trim());
            double length = Double.parseDouble(lengthField.getText().trim());
            double cost = Double.parseDouble(costField.getText().trim());

            if (rollCode.isEmpty()) {
                showAlert("Invalid Input", "Please enter a unique Roll Batch Code.");
                return;
            }

            scanBtn.setDisable(true);
            progressIndicator.setVisible(true);
            statusLabel.setText("Scanning fabric surface & running ML prediction...");

            Task<String> inspectionTask = new Task<>() {
                private DetectionResult cvResult;
                private PredictionOutput mlResult;

                @Override
                protected String call() throws Exception {
                    String outPath = System.getProperty("java.io.tmpdir") + File.separator + "scanned_" + selectedImageFile.getName();
                    cvResult = cvEngine.scanFabricImage(selectedImageFile.getAbsolutePath(), outPath);
                    mlResult = mlEngine.predictScrapAndLoss(fabricType, gsm, width, length, cvResult.defects.size(), cost);

                    return inspectionDAO.saveFullInspection(
                            rollCode, fabricType, gsm, width, length, cost,
                            currentUserId, outPath, cvResult.defects,
                            mlResult.scrapPercentage, mlResult.financialLossInr
                    );
                }

                @Override
                protected void succeeded() {
                    String autoGrade = getValue();
                    fabricImageView.setImage(new Image(new File(cvResult.processedImagePath).toURI().toString()));
                    defectCountLabel.setText(String.valueOf(cvResult.defects.size()));
                    gradeLabel.setText("GRADE " + autoGrade);
                    scrapPctLabel.setText(mlResult.scrapPercentage + "%");
                    lossAmountLabel.setText("₹" + mlResult.financialLossInr);

                    statusLabel.setText("Saved to MySQL! Auto-assigned Grade " + autoGrade + ".");
                    rollCodeField.setText("ROLL-" + (System.currentTimeMillis() % 10000));
                    refreshHistoryTable();
                    scanBtn.setDisable(false);
                    progressIndicator.setVisible(false);
                }

                @Override
                protected void failed() {
                    Throwable ex = getException();
                    statusLabel.setText("Error: " + ex.getMessage());
                    ex.printStackTrace();
                    scanBtn.setDisable(false);
                    progressIndicator.setVisible(false);
                }
            };

            new Thread(inspectionTask).start();

        } catch (NumberFormatException e) {
            showAlert("Invalid Numbers", "Please enter valid numeric values for GSM, Width, Length, and Cost.");
        }
    }

    private void refreshHistoryTable() {
        try {
            List<InspectionRecord> records = inspectionDAO.getAllInspectionSummaries();
            historyTable.setItems(FXCollections.observableArrayList(records));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showAlert(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}