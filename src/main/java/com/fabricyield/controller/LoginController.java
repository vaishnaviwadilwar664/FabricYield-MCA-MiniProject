package com.fabricyield.controller;

import com.fabricyield.dao.InspectionDAO;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Screen;
import javafx.stage.Stage;

public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label errorLabel;

    private final InspectionDAO inspectionDAO = new InspectionDAO();

    @FXML
    public void handleLogin(ActionEvent event) {
        String user = usernameField.getText().trim();
        String pass = passwordField.getText().trim();

        if (user.isEmpty() || pass.isEmpty()) {
            errorLabel.setText("Please enter both username and password.");
            return;
        }

        try {
            int userId = inspectionDAO.authenticateUser(user, pass);
            if (userId != -1) {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/dashboard.fxml"));
                Scene scene = new Scene(loader.load());

                DashboardController controller = loader.getController();
                controller.initSession(userId, user);

                Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
                stage.setTitle("FabricYield AI — Quality Control & Scrap Forecasting Workstation");
                stage.setScene(scene);

                // Fit the window cleanly to full desktop screen bounds and maximize
                Rectangle2D visualBounds = Screen.getPrimary().getVisualBounds();
                stage.setX(visualBounds.getMinX());
                stage.setY(visualBounds.getMinY());
                stage.setWidth(visualBounds.getWidth());
                stage.setHeight(visualBounds.getHeight());
                Platform.runLater(() -> stage.setMaximized(true));
            } else {
                errorLabel.setText("Invalid credentials. Try admin / admin123");
            }
        } catch (Exception e) {
            errorLabel.setText("Database Error: Check MySQL connection in DBConnection.java");
            e.printStackTrace();
        }
    }
}