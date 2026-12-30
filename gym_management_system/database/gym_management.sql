-- ============================================================================
-- Gym Management System - Complete SQL Script (MySQL 8.0)
-- Database: GymManagementDB
-- ============================================================================

CREATE DATABASE IF NOT EXISTS GymManagementDB;
USE GymManagementDB;

-- ============================================================================
-- 1. Table Definitions (Actual Schema + Keys, Constraints & Indexes)
-- ============================================================================

CREATE TABLE IF NOT EXISTS Members (
    MemberID INT AUTO_INCREMENT PRIMARY KEY,
    FirstName VARCHAR(50) NOT NULL,
    LastName VARCHAR(50) NOT NULL,
    Gender VARCHAR(10),
    DateOfBirth DATE,
    Phone VARCHAR(20),
    Email VARCHAR(100) UNIQUE,
    JoinDate DATE NOT NULL,
    CONSTRAINT chk_members_firstname_alpha CHECK (REGEXP_LIKE(FirstName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    CONSTRAINT chk_members_lastname_alpha CHECK (REGEXP_LIKE(LastName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    CONSTRAINT chk_members_phone_numeric CHECK (Phone IS NULL OR REGEXP_LIKE(Phone, '^[0-9]+$')),
    INDEX idx_members_name (FirstName, LastName),
    INDEX idx_members_joindate (JoinDate)
);

CREATE TABLE IF NOT EXISTS Trainers (
    TrainerID INT AUTO_INCREMENT PRIMARY KEY,
    FirstName VARCHAR(50) NOT NULL,
    LastName VARCHAR(50) NOT NULL,
    Specialization VARCHAR(100),
    Phone VARCHAR(20),
    Email VARCHAR(100) UNIQUE,
    Salary DECIMAL(10,2),
    CONSTRAINT chk_trainers_firstname_alpha CHECK (REGEXP_LIKE(FirstName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    CONSTRAINT chk_trainers_lastname_alpha CHECK (REGEXP_LIKE(LastName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    CONSTRAINT chk_trainers_phone_numeric CHECK (Phone IS NULL OR REGEXP_LIKE(Phone, '^[0-9]+$')),
    CONSTRAINT chk_trainers_salary_nonneg CHECK (Salary IS NULL OR Salary >= 0),
    INDEX idx_trainers_name (FirstName, LastName),
    INDEX idx_trainers_spec (Specialization)
);

CREATE TABLE IF NOT EXISTS MembershipPlans (
    PlanID INT AUTO_INCREMENT PRIMARY KEY,
    PlanName VARCHAR(50) NOT NULL,
    DurationMonths INT NOT NULL,
    Price DECIMAL(10,2) NOT NULL,
    Description VARCHAR(255),
    CONSTRAINT chk_plans_name_alpha CHECK (REGEXP_LIKE(PlanName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    CONSTRAINT chk_plans_duration_pos CHECK (DurationMonths > 0),
    CONSTRAINT chk_plans_price_nonneg CHECK (Price >= 0),
    INDEX idx_plans_name (PlanName)
);

CREATE TABLE IF NOT EXISTS Memberships (
    MembershipID INT AUTO_INCREMENT PRIMARY KEY,
    MemberID INT NOT NULL,
    PlanID INT NOT NULL,
    StartDate DATE NOT NULL,
    EndDate DATE NOT NULL,
    Status VARCHAR(20) DEFAULT 'Active',
    CONSTRAINT chk_memberships_dates CHECK (EndDate >= StartDate),
    CONSTRAINT fk_memberships_member FOREIGN KEY (MemberID) REFERENCES Members(MemberID),
    CONSTRAINT fk_memberships_plan FOREIGN KEY (PlanID) REFERENCES MembershipPlans(PlanID),
    INDEX idx_memberships_status (Status),
    INDEX idx_memberships_dates (StartDate, EndDate)
);

CREATE TABLE IF NOT EXISTS Payments (
    PaymentID INT AUTO_INCREMENT PRIMARY KEY,
    MembershipID INT NOT NULL,
    PaymentDate DATE NOT NULL,
    Amount DECIMAL(10,2) NOT NULL,
    PaymentMethod VARCHAR(30),
    PaymentStatus VARCHAR(20) DEFAULT 'Paid',
    CONSTRAINT chk_payments_amount_pos CHECK (Amount > 0),
    CONSTRAINT fk_payments_membership FOREIGN KEY (MembershipID) REFERENCES Memberships(MembershipID),
    INDEX idx_payments_date_status (PaymentDate, PaymentStatus),
    INDEX idx_payments_method (PaymentMethod)
);

CREATE TABLE IF NOT EXISTS WorkoutPlans (
    WorkoutPlanID INT AUTO_INCREMENT PRIMARY KEY,
    MemberID INT NOT NULL,
    TrainerID INT NOT NULL,
    PlanName VARCHAR(100) NOT NULL,
    Description VARCHAR(255),
    StartDate DATE,
    EndDate DATE,
    CONSTRAINT chk_workout_name_alpha CHECK (REGEXP_LIKE(PlanName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    CONSTRAINT chk_workout_dates CHECK (EndDate IS NULL OR StartDate IS NULL OR EndDate >= StartDate),
    CONSTRAINT fk_workout_member FOREIGN KEY (MemberID) REFERENCES Members(MemberID),
    CONSTRAINT fk_workout_trainer FOREIGN KEY (TrainerID) REFERENCES Trainers(TrainerID),
    INDEX idx_workout_dates (StartDate, EndDate)
);

CREATE TABLE IF NOT EXISTS Attendance (
    AttendanceID INT AUTO_INCREMENT PRIMARY KEY,
    MemberID INT NOT NULL,
    AttendanceDate DATE NOT NULL,
    CheckInTime TIME,
    CheckOutTime TIME,
    CONSTRAINT chk_attendance_times CHECK (CheckOutTime IS NULL OR CheckInTime IS NULL OR CheckOutTime >= CheckInTime),
    CONSTRAINT fk_attendance_member FOREIGN KEY (MemberID) REFERENCES Members(MemberID),
    INDEX idx_attendance_date (AttendanceDate)
);

-- ============================================================================
-- 1b. ALTER TABLE Migration (For an existing database without CHECK constraints)
-- ============================================================================
/*
ALTER TABLE Members
    ADD CONSTRAINT chk_members_firstname_alpha CHECK (REGEXP_LIKE(FirstName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    ADD CONSTRAINT chk_members_lastname_alpha CHECK (REGEXP_LIKE(LastName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    ADD CONSTRAINT chk_members_phone_numeric CHECK (Phone IS NULL OR REGEXP_LIKE(Phone, '^[0-9]+$'));

ALTER TABLE Trainers
    ADD CONSTRAINT chk_trainers_firstname_alpha CHECK (REGEXP_LIKE(FirstName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    ADD CONSTRAINT chk_trainers_lastname_alpha CHECK (REGEXP_LIKE(LastName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    ADD CONSTRAINT chk_trainers_phone_numeric CHECK (Phone IS NULL OR REGEXP_LIKE(Phone, '^[0-9]+$')),
    ADD CONSTRAINT chk_trainers_salary_nonneg CHECK (Salary IS NULL OR Salary >= 0);

ALTER TABLE MembershipPlans
    ADD CONSTRAINT chk_plans_name_alpha CHECK (REGEXP_LIKE(PlanName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    ADD CONSTRAINT chk_plans_duration_pos CHECK (DurationMonths > 0),
    ADD CONSTRAINT chk_plans_price_nonneg CHECK (Price >= 0);

ALTER TABLE Memberships
    ADD CONSTRAINT chk_memberships_dates CHECK (EndDate >= StartDate);

ALTER TABLE Payments
    ADD CONSTRAINT chk_payments_amount_pos CHECK (Amount > 0);

ALTER TABLE WorkoutPlans
    ADD CONSTRAINT chk_workout_name_alpha CHECK (REGEXP_LIKE(PlanName, '^[A-Za-z]+( [A-Za-z]+)*$', 'c')),
    ADD CONSTRAINT chk_workout_dates CHECK (EndDate IS NULL OR StartDate IS NULL OR EndDate >= StartDate);

ALTER TABLE Attendance
    ADD CONSTRAINT chk_attendance_times CHECK (CheckOutTime IS NULL OR CheckInTime IS NULL OR CheckOutTime >= CheckInTime);
*/

-- ============================================================================
-- 2. Sample Data (Run only on a fresh/empty database)
-- ============================================================================

INSERT INTO Members (FirstName, LastName, Gender, DateOfBirth, Phone, Email, JoinDate) VALUES
('Ali', 'Khan', 'Male', '2002-05-15', '03001234567', 'ali@gmail.com', '2026-01-10'),
('Ahmed', 'Raza', 'Male', '2001-08-20', '03011234567', 'ahmed@gmail.com', '2026-01-12'),
('Sara', 'Malik', 'Female', '2003-03-11', '03021234567', 'sara@gmail.com', '2026-01-15'),
('Ayesha', 'Noor', 'Female', '2002-11-25', '03031234567', 'ayesha@gmail.com', '2026-01-18'),
('Usman', 'Ali', 'Male', '2000-07-09', '03041234567', 'usman@gmail.com', '2026-01-20');

INSERT INTO Trainers (FirstName, LastName, Specialization, Phone, Email, Salary) VALUES
('Hamza', 'Khan', 'Weight Training', '03051234567', 'hamza@gmail.com', 45000.00),
('Bilal', 'Ahmed', 'Cardio Training', '03061234567', 'bilal@gmail.com', 40000.00),
('Usman', 'Raza', 'Bodybuilding', '03071234567', 'usman.trainer@gmail.com', 50000.00);

INSERT INTO MembershipPlans (PlanName, DurationMonths, Price, Description) VALUES
('Basic', 1, 3000.00, 'Basic gym access'),
('Standard', 3, 8000.00, 'Gym access with basic facilities'),
('Premium', 6, 14000.00, 'Full gym access with additional facilities'),
('Annual', 12, 25000.00, 'One year full gym membership');

INSERT INTO Memberships (MemberID, PlanID, StartDate, EndDate, Status) VALUES
(1, 1, '2026-01-10', '2026-02-10', 'Active'),
(2, 2, '2026-01-12', '2026-04-12', 'Active'),
(3, 3, '2026-01-15', '2026-07-15', 'Active'),
(4, 4, '2026-01-18', '2027-01-18', 'Active'),
(5, 1, '2026-01-20', '2026-02-20', 'Expired');

INSERT INTO Payments (MembershipID, PaymentDate, Amount, PaymentMethod, PaymentStatus) VALUES
(1, '2026-01-10', 3000.00, 'Cash', 'Paid'),
(2, '2026-01-12', 8000.00, 'Card', 'Paid'),
(3, '2026-01-15', 14000.00, 'Online', 'Paid'),
(4, '2026-01-18', 25000.00, 'Cash', 'Paid'),
(5, '2026-01-20', 3000.00, 'Card', 'Pending');

INSERT INTO WorkoutPlans (MemberID, TrainerID, PlanName, Description, StartDate, EndDate) VALUES
(1, 1, 'Muscle Building', 'Strength training and muscle growth', '2026-01-10', '2026-03-10'),
(2, 2, 'Weight Loss', 'Cardio and fat loss exercises', '2026-01-12', '2026-03-12'),
(3, 3, 'Fitness Training', 'General fitness and endurance', '2026-01-15', '2026-03-15'),
(4, 1, 'Strength Training', 'Full body strength exercises', '2026-01-18', '2026-03-18'),
(5, 2, 'Cardio Plan', 'Cardiovascular fitness program', '2026-01-20', '2026-03-20');

INSERT INTO Attendance (MemberID, AttendanceDate, CheckInTime, CheckOutTime) VALUES
(1, '2026-01-21', '08:00:00', '10:00:00'),
(2, '2026-01-21', '09:00:00', '11:00:00'),
(3, '2026-01-21', '10:00:00', '12:00:00'),
(4, '2026-01-21', '07:30:00', '09:30:00'),
(5, '2026-01-21', '11:00:00', '13:00:00');

-- ============================================================================
-- 3. Useful SQL Queries (12 Analytical & Operational Queries)
-- ============================================================================

-- Query 1: All members sorted alphabetically with age
SELECT
    MemberID,
    CONCAT(FirstName, ' ', LastName) AS FullName,
    Gender,
    DateOfBirth,
    TIMESTAMPDIFF(YEAR, DateOfBirth, CURDATE()) AS Age,
    Phone,
    Email,
    JoinDate
FROM Members
ORDER BY FirstName ASC, LastName ASC;

-- Query 2: Active memberships with member contact & plan details
SELECT
    ms.MembershipID,
    CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
    m.Phone,
    mp.PlanName,
    mp.Price,
    ms.StartDate,
    ms.EndDate,
    ms.Status
FROM Memberships ms
JOIN Members m ON ms.MemberID = m.MemberID
JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
WHERE ms.Status = 'Active'
ORDER BY ms.EndDate ASC;

-- Query 3: Total Paid vs Pending revenue summary
SELECT
    PaymentStatus,
    COUNT(*) AS TransactionCount,
    COALESCE(SUM(Amount), 0) AS TotalAmount
FROM Payments
GROUP BY PaymentStatus
ORDER BY TotalAmount DESC;

-- Query 4: Revenue breakdown by payment method
SELECT
    COALESCE(PaymentMethod, 'Unspecified') AS PaymentMethod,
    COUNT(*) AS PaymentsCount,
    SUM(CASE WHEN PaymentStatus = 'Paid' THEN Amount ELSE 0 END) AS PaidRevenue
FROM Payments
GROUP BY PaymentMethod
ORDER BY PaidRevenue DESC;

-- Query 5: Membership plan enrollment and revenue performance
SELECT
    mp.PlanID,
    mp.PlanName,
    mp.DurationMonths,
    mp.Price,
    COUNT(ms.MembershipID) AS TotalEnrollments,
    SUM(CASE WHEN ms.Status = 'Active' THEN 1 ELSE 0 END) AS ActiveEnrollments,
    COALESCE(SUM(CASE WHEN p.PaymentStatus = 'Paid' THEN p.Amount ELSE 0 END), 0) AS CollectedRevenue
FROM MembershipPlans mp
LEFT JOIN Memberships ms ON mp.PlanID = ms.PlanID
LEFT JOIN Payments p ON ms.MembershipID = p.MembershipID
GROUP BY mp.PlanID, mp.PlanName, mp.DurationMonths, mp.Price
ORDER BY CollectedRevenue DESC;

-- Query 6: Trainer workload (assigned workout plans per trainer)
SELECT
    t.TrainerID,
    CONCAT(t.FirstName, ' ', t.LastName) AS TrainerName,
    t.Specialization,
    t.Salary,
    COUNT(w.WorkoutPlanID) AS AssignedWorkoutPlans
FROM Trainers t
LEFT JOIN WorkoutPlans w ON t.TrainerID = w.TrainerID
GROUP BY t.TrainerID, t.FirstName, t.LastName, t.Specialization, t.Salary
ORDER BY AssignedWorkoutPlans DESC, TrainerName ASC;

-- Query 7: Members with pending payments or expired memberships
SELECT
    m.MemberID,
    CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
    m.Phone,
    mp.PlanName,
    ms.Status AS MembershipStatus,
    p.Amount,
    p.PaymentStatus
FROM Memberships ms
JOIN Members m ON ms.MemberID = m.MemberID
JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
LEFT JOIN Payments p ON ms.MembershipID = p.MembershipID
WHERE ms.Status = 'Expired' OR p.PaymentStatus = 'Pending'
ORDER BY ms.EndDate DESC;

-- Query 8: Member attendance duration summary
SELECT
    m.MemberID,
    CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
    COUNT(a.AttendanceID) AS TotalVisits,
    ROUND(
        COALESCE(SUM(TIMESTAMPDIFF(MINUTE, a.CheckInTime, a.CheckOutTime)), 0) / 60.0,
        2
    ) AS TotalHoursSpent
FROM Members m
LEFT JOIN Attendance a ON m.MemberID = a.MemberID
GROUP BY m.MemberID, m.FirstName, m.LastName
ORDER BY TotalVisits DESC, TotalHoursSpent DESC;

-- Query 9: Detailed daily attendance log
SELECT
    a.AttendanceID,
    CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
    a.AttendanceDate,
    a.CheckInTime,
    a.CheckOutTime,
    TIMESTAMPDIFF(MINUTE, a.CheckInTime, a.CheckOutTime) AS DurationMinutes
FROM Attendance a
JOIN Members m ON a.MemberID = m.MemberID
ORDER BY a.AttendanceDate DESC, a.CheckInTime ASC;

-- Query 10: Members who do not currently have an Active membership
SELECT
    m.MemberID,
    CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
    m.Email,
    m.Phone
FROM Members m
WHERE NOT EXISTS (
    SELECT 1
    FROM Memberships ms
    WHERE ms.MemberID = m.MemberID
      AND ms.Status = 'Active'
);

-- Query 11: Most popular and highest-priced membership plans
SELECT
    mp.PlanName,
    mp.Price,
    COUNT(ms.MembershipID) AS Signups
FROM MembershipPlans mp
LEFT JOIN Memberships ms ON mp.PlanID = ms.PlanID
GROUP BY mp.PlanID, mp.PlanName, mp.Price
ORDER BY Signups DESC, mp.Price DESC;

-- Query 12: Complete member overview (membership + workout plan + trainer)
SELECT
    m.MemberID,
    CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
    mp.PlanName AS MembershipPlan,
    ms.Status AS MembershipStatus,
    w.PlanName AS WorkoutPlan,
    CONCAT(t.FirstName, ' ', t.LastName) AS TrainerName
FROM Members m
LEFT JOIN Memberships ms ON m.MemberID = ms.MemberID
LEFT JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
LEFT JOIN WorkoutPlans w ON m.MemberID = w.MemberID
LEFT JOIN Trainers t ON w.TrainerID = t.TrainerID
ORDER BY m.MemberID;

-- ============================================================================
-- 4. Stored Procedures for Gym Management Operations
-- ============================================================================

DELIMITER //

DROP PROCEDURE IF EXISTS sp_GetDashboardSummary //
CREATE PROCEDURE sp_GetDashboardSummary()
BEGIN
    SELECT
        (SELECT COUNT(*) FROM Members) AS TotalMembers,
        (SELECT COUNT(*) FROM Trainers) AS TotalTrainers,
        (SELECT COUNT(*) FROM Memberships WHERE Status = 'Active') AS ActiveMemberships,
        (SELECT COALESCE(SUM(Amount), 0) FROM Payments WHERE PaymentStatus = 'Paid') AS TotalRevenue,
        (SELECT COALESCE(SUM(Amount), 0) FROM Payments WHERE PaymentStatus = 'Pending') AS PendingRevenue;
END //

DROP PROCEDURE IF EXISTS sp_GetMemberProfile //
CREATE PROCEDURE sp_GetMemberProfile(IN p_MemberID INT)
BEGIN
    SELECT * FROM Members WHERE MemberID = p_MemberID;

    SELECT
        ms.MembershipID,
        mp.PlanName,
        mp.Price,
        ms.StartDate,
        ms.EndDate,
        ms.Status
    FROM Memberships ms
    JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
    WHERE ms.MemberID = p_MemberID
    ORDER BY ms.StartDate DESC;

    SELECT
        w.WorkoutPlanID,
        w.PlanName,
        w.Description,
        CONCAT(t.FirstName, ' ', t.LastName) AS TrainerName,
        w.StartDate,
        w.EndDate
    FROM WorkoutPlans w
    JOIN Trainers t ON w.TrainerID = t.TrainerID
    WHERE w.MemberID = p_MemberID;
END //

DROP PROCEDURE IF EXISTS sp_EnrollMemberInPlan //
CREATE PROCEDURE sp_EnrollMemberInPlan(
    IN p_MemberID INT,
    IN p_PlanID INT,
    IN p_StartDate DATE,
    IN p_PaymentMethod VARCHAR(30),
    IN p_PaymentStatus VARCHAR(20)
)
BEGIN
    DECLARE v_Duration INT;
    DECLARE v_Price DECIMAL(10,2);
    DECLARE v_EndDate DATE;
    DECLARE v_MembershipID INT;

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SELECT DurationMonths, Price
    INTO v_Duration, v_Price
    FROM MembershipPlans
    WHERE PlanID = p_PlanID;

    IF v_Duration IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Membership plan not found.';
    END IF;

    SET v_EndDate = DATE_ADD(p_StartDate, INTERVAL v_Duration MONTH);

    START TRANSACTION;
        INSERT INTO Memberships (MemberID, PlanID, StartDate, EndDate, Status)
        VALUES (p_MemberID, p_PlanID, p_StartDate, v_EndDate, 'Active');

        SET v_MembershipID = LAST_INSERT_ID();

        INSERT INTO Payments (MembershipID, PaymentDate, Amount, PaymentMethod, PaymentStatus)
        VALUES (v_MembershipID, p_StartDate, v_Price, p_PaymentMethod, p_PaymentStatus);
    COMMIT;

    SELECT v_MembershipID AS NewMembershipID, v_EndDate AS EndDate, v_Price AS ChargedAmount;
END //

DROP PROCEDURE IF EXISTS sp_LogMemberAttendance //
CREATE PROCEDURE sp_LogMemberAttendance(
    IN p_MemberID INT,
    IN p_AttendanceDate DATE,
    IN p_CheckIn TIME,
    IN p_CheckOut TIME
)
BEGIN
    INSERT INTO Attendance (MemberID, AttendanceDate, CheckInTime, CheckOutTime)
    VALUES (p_MemberID, p_AttendanceDate, p_CheckIn, p_CheckOut);

    SELECT LAST_INSERT_ID() AS NewAttendanceID;
END //

DROP PROCEDURE IF EXISTS sp_ExpireOverdueMemberships //
CREATE PROCEDURE sp_ExpireOverdueMemberships(IN p_AsOfDate DATE)
BEGIN
    UPDATE Memberships
    SET Status = 'Expired'
    WHERE Status = 'Active'
      AND EndDate < p_AsOfDate;

    SELECT ROW_COUNT() AS ExpiredCount;
END //

DELIMITER ;
