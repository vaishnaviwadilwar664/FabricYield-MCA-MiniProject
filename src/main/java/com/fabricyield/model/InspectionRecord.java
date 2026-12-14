package com.fabricyield.model;

public class InspectionRecord {
    private String rollCode;
    private String fabricType;
    private int gsm;
    private double lengthMeters;
    private int totalDefects;
    private String rollGrade;
    private double predictedScrapPct;
    private double estimatedLossAmount;
    private String inspectionDate;

    public InspectionRecord(String rollCode, String fabricType, int gsm, double lengthMeters,
                            int totalDefects, String rollGrade, double predictedScrapPct,
                            double estimatedLossAmount, String inspectionDate) {
        this.rollCode = rollCode;
        this.fabricType = fabricType;
        this.gsm = gsm;
        this.lengthMeters = lengthMeters;
        this.totalDefects = totalDefects;
        this.rollGrade = rollGrade;
        this.predictedScrapPct = predictedScrapPct;
        this.estimatedLossAmount = estimatedLossAmount;
        this.inspectionDate = inspectionDate;
    }

    public String getRollCode() { return rollCode; }
    public String getFabricType() { return fabricType; }
    public int getGsm() { return gsm; }
    public double getLengthMeters() { return lengthMeters; }
    public int getTotalDefects() { return totalDefects; }
    public String getRollGrade() { return rollGrade; }
    public double getPredictedScrapPct() { return predictedScrapPct; }
    public double getEstimatedLossAmount() { return estimatedLossAmount; }
    public String getInspectionDate() { return inspectionDate; }
}