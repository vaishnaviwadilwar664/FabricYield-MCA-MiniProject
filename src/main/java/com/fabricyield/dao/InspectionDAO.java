package com.fabricyield.dao;

import com.fabricyield.ai.DefectDetectorCV.DetectedDefect;
import com.fabricyield.model.InspectionRecord;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class InspectionDAO {

    // 1. Validate User Login against MySQL `users` table
    public int authenticateUser(String username, String password) throws SQLException {
        String sql = "SELECT user_id FROM users WHERE username = ? AND password_hash = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, username);
            stmt.setString(2, password);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("user_id");
            }
        }
        return -1; // Invalid credentials
    }

    // 2. Save Full Inspection (3NF Transaction across 4 tables + Auto-Grading SQL Trigger)
    public String saveFullInspection(String rollCode, String fabricType, int gsm, double widthInches,
                                     double lengthMeters, double costPerMeter, int inspectorId,
                                     String imagePath, List<DetectedDefect> defects,
                                     double scrapPct, double lossAmount) throws SQLException {
        Connection conn = null;
        try {
            conn = DBConnection.getConnection();
            conn.setAutoCommit(false);

            // Step A: Insert into `fabric_rolls`
            int rollId;
            String rollSql = "INSERT INTO fabric_rolls (roll_code, fabric_type, gsm, width_inches, length_meters, cost_per_meter) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement psRoll = conn.prepareStatement(rollSql, Statement.RETURN_GENERATED_KEYS)) {
                psRoll.setString(1, rollCode);
                psRoll.setString(2, fabricType);
                psRoll.setInt(3, gsm);
                psRoll.setDouble(4, widthInches);
                psRoll.setDouble(5, lengthMeters);
                psRoll.setDouble(6, costPerMeter);
                psRoll.executeUpdate();
                ResultSet keys = psRoll.getGeneratedKeys();
                keys.next();
                rollId = keys.getInt(1);
            }

            // Step B: Insert into `inspections` (SQL Trigger `trg_auto_grade_roll` auto-sets A/B/C grade!)
            int inspectionId;
            String inspSql = "INSERT INTO inspections (roll_id, inspector_id, image_path, total_defects) VALUES (?, ?, ?, ?)";
            try (PreparedStatement psInsp = conn.prepareStatement(inspSql, Statement.RETURN_GENERATED_KEYS)) {
                psInsp.setInt(1, rollId);
                psInsp.setInt(2, inspectorId);
                psInsp.setString(3, imagePath);
                psInsp.setInt(4, defects.size());
                psInsp.executeUpdate();
                ResultSet keys = psInsp.getGeneratedKeys();
                keys.next();
                inspectionId = keys.getInt(1);
            }

            // Step C: Insert every bounding box into `defect_logs`
            String defectSql = "INSERT INTO defect_logs (inspection_id, defect_type, coord_x, coord_y, bounding_w, bounding_h) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement psDef = conn.prepareStatement(defectSql)) {
                for (DetectedDefect d : defects) {
                    psDef.setInt(1, inspectionId);
                    psDef.setString(2, d.defectType);
                    psDef.setInt(3, d.x);
                    psDef.setInt(4, d.y);
                    psDef.setInt(5, d.width);
                    psDef.setInt(6, d.height);
                    psDef.addBatch();
                }
                psDef.executeBatch();
            }

            // Step D: Insert ML prediction into `yield_predictions`
            String predSql = "INSERT INTO yield_predictions (inspection_id, predicted_scrap_pct, estimated_loss_amount) VALUES (?, ?, ?)";
            try (PreparedStatement psPred = conn.prepareStatement(predSql)) {
                psPred.setInt(1, inspectionId);
                psPred.setDouble(2, scrapPct);
                psPred.setDouble(3, lossAmount);
                psPred.executeUpdate();
            }

            // Fetch the auto-assigned Roll Grade from the SQL Trigger
            String assignedGrade = "A";
            try (PreparedStatement psGrade = conn.prepareStatement("SELECT roll_grade FROM inspections WHERE inspection_id = ?")) {
                psGrade.setInt(1, inspectionId);
                ResultSet rs = psGrade.executeQuery();
                if (rs.next()) {
                    assignedGrade = rs.getString("roll_grade");
                }
            }

            conn.commit();
            return assignedGrade;

        } catch (SQLException ex) {
            if (conn != null) conn.rollback();
            throw ex;
        } finally {
            if (conn != null) {
                conn.setAutoCommit(true);
                conn.close();
            }
        }
    }

    // 3. Query Analytical View `vw_inspection_summary` for Dashboard History Table
    public List<InspectionRecord> getAllInspectionSummaries() throws SQLException {
        List<InspectionRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM vw_inspection_summary ORDER BY inspection_date DESC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                list.add(new InspectionRecord(
                        rs.getString("roll_code"),
                        rs.getString("fabric_type"),
                        rs.getInt("gsm"),
                        rs.getDouble("length_meters"),
                        rs.getInt("total_defects"),
                        rs.getString("roll_grade"),
                        rs.getDouble("predicted_scrap_pct"),
                        rs.getDouble("estimated_loss_amount"),
                        rs.getString("inspection_date")
                ));
            }
        }
        return list;
    }
}