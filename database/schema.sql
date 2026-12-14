CREATE DATABASE IF NOT EXISTS fabricyield_db;
USE fabricyield_db;

CREATE TABLE users (
                       user_id INT AUTO_INCREMENT PRIMARY KEY,
                       username VARCHAR(50) UNIQUE NOT NULL,
                       password_hash VARCHAR(255) NOT NULL,
                       full_name VARCHAR(100),
                       role ENUM('ADMIN', 'OPERATOR') DEFAULT 'OPERATOR'
);

INSERT INTO users (username, password_hash, full_name, role)
VALUES ('admin', 'admin123', 'Vaishnavi Admin', 'ADMIN');

CREATE TABLE fabric_rolls (
                              roll_id INT AUTO_INCREMENT PRIMARY KEY,
                              roll_code VARCHAR(50) UNIQUE NOT NULL,
                              fabric_type VARCHAR(50) NOT NULL,
                              gsm INT NOT NULL,
                              width_inches DOUBLE NOT NULL,
                              length_meters DOUBLE NOT NULL,
                              cost_per_meter DOUBLE NOT NULL
);

CREATE TABLE inspections (
                             inspection_id INT AUTO_INCREMENT PRIMARY KEY,
                             roll_id INT NOT NULL,
                             inspector_id INT NOT NULL,
                             inspection_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                             image_path VARCHAR(255),
                             total_defects INT NOT NULL,
                             roll_grade CHAR(1),
                             FOREIGN KEY (roll_id) REFERENCES fabric_rolls(roll_id),
                             FOREIGN KEY (inspector_id) REFERENCES users(user_id)
);

CREATE TABLE defect_logs (
                             defect_id INT AUTO_INCREMENT PRIMARY KEY,
                             inspection_id INT NOT NULL,
                             defect_type VARCHAR(50),
                             coord_x INT,
                             coord_y INT,
                             bounding_w INT,
                             bounding_h INT,
                             FOREIGN KEY (inspection_id) REFERENCES inspections(inspection_id)
);

CREATE TABLE yield_predictions (
                                   prediction_id INT AUTO_INCREMENT PRIMARY KEY,
                                   inspection_id INT NOT NULL,
                                   predicted_scrap_pct DOUBLE,
                                   estimated_loss_amount DOUBLE,
                                   created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                                   FOREIGN KEY (inspection_id) REFERENCES inspections(inspection_id)
);

DELIMITER //
CREATE TRIGGER trg_auto_grade_roll
    BEFORE INSERT ON inspections
    FOR EACH ROW
BEGIN
    IF NEW.total_defects <= 1 THEN
        SET NEW.roll_grade = 'A';
    ELSEIF NEW.total_defects <= 5 THEN
        SET NEW.roll_grade = 'B';
    ELSE
        SET NEW.roll_grade = 'C';
END IF;
END;//
DELIMITER ;

CREATE VIEW vw_inspection_summary AS
SELECT
    r.roll_code,
    r.fabric_type,
    r.gsm,
    r.length_meters,
    i.total_defects,
    i.roll_grade,
    y.predicted_scrap_pct,
    y.estimated_loss_amount,
    i.inspection_date
FROM inspections i
         JOIN fabric_rolls r ON i.roll_id = r.roll_id
         JOIN yield_predictions y ON i.inspection_id = y.inspection_id;