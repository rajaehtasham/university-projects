from datetime import date, datetime, timedelta
from decimal import Decimal, InvalidOperation
import re
from flask import Flask, flash, redirect, render_template, request, url_for
import mysql.connector

from config import Config
from db import execute_query, fetch_all, fetch_one, format_db_error

app = Flask(__name__)
app.config.from_object(Config)


# ---------------------------------------------------------------------------
# Template Filters & Shared Helpers
# ---------------------------------------------------------------------------
def _timedelta_to_hhmm(value):
    """Convert MySQL TIME (timedelta/time/str) into HH:MM string."""
    if value is None or value == "":
        return ""
    if isinstance(value, timedelta):
        total_seconds = int(value.total_seconds())
        hours = (total_seconds // 3600) % 24
        minutes = (total_seconds % 3600) // 60
        return f"{hours:02d}:{minutes:02d}"
    if hasattr(value, "strftime"):
        return value.strftime("%H:%M")
    return str(value)[:5]


@app.template_filter("format_time")
def format_time_filter(value):
    hhmm = _timedelta_to_hhmm(value)
    return hhmm if hhmm else "-"


@app.template_filter("format_time_input")
def format_time_input_filter(value):
    return _timedelta_to_hhmm(value)


ALPHA_NAME_RE = re.compile(r"^[A-Za-z]+(?: [A-Za-z]+)*$")
NUMERIC_DIGITS_RE = re.compile(r"^[0-9]+$")
INT_RE = re.compile(r"^-?[0-9]+$")
DECIMAL_RE = re.compile(r"^-?[0-9]+(?:\.[0-9]+)?$")


def clean_str(name):
    val = request.form.get(name, "").strip()
    return val if val else None


def parse_alpha_name(name, label):
    """Validate that a required name field contains only alphabets (and single spaces)."""
    raw = request.form.get(name, "").strip()
    if not raw:
        raise ValueError(f"{label} is required.")
    if not ALPHA_NAME_RE.fullmatch(raw):
        raise ValueError(f"{label} must contain only alphabets (no numbers or special characters).")
    return raw


def parse_numeric_digits(name, label, required=False):
    """Validate that a string numeric field (such as Phone) contains only digits."""
    raw = request.form.get(name, "").strip()
    if not raw:
        if required:
            raise ValueError(f"{label} is required.")
        return None
    if not NUMERIC_DIGITS_RE.fullmatch(raw):
        raise ValueError(f"{label} must contain only numerical digits.")
    return raw


def parse_int(name, label):
    raw = request.form.get(name, "").strip()
    if not raw:
        raise ValueError(f"{label} is required.")
    if not INT_RE.fullmatch(raw):
        raise ValueError(f"{label} must contain only numerical integer data.")
    return int(raw)


def parse_decimal(name, label, required=True):
    raw = request.form.get(name, "").strip()
    if not raw:
        if required:
            raise ValueError(f"{label} is required.")
        return None
    if not DECIMAL_RE.fullmatch(raw):
        raise ValueError(f"{label} must contain only numerical data.")
    try:
        return Decimal(raw)
    except InvalidOperation as exc:
        raise ValueError(f"{label} must contain only numerical data.") from exc


def parse_date_str(name, label, required=True):
    raw = request.form.get(name, "").strip()
    if not raw:
        if required:
            raise ValueError(f"{label} is required.")
        return None
    try:
        datetime.strptime(raw, "%Y-%m-%d")
        return raw
    except ValueError as exc:
        raise ValueError(f"{label} must be a valid date (YYYY-MM-DD).") from exc


def parse_time_str(name):
    raw = request.form.get(name, "").strip()
    if not raw:
        return None
    return f"{raw}:00" if len(raw) == 5 else raw


def run_db_action(fn, redirect_endpoint, success_message):
    """Execute a DB mutation route handler with uniform validation & error flashing."""
    try:
        fn()
        flash(success_message, "success")
    except ValueError as exc:
        flash(str(exc), "danger")
    except mysql.connector.Error as err:
        flash(format_db_error(err), "danger")
    return redirect(url_for(redirect_endpoint))


def get_member_options():
    return fetch_all(
        "SELECT MemberID, FirstName, LastName FROM Members ORDER BY FirstName, LastName"
    )


def get_trainer_options():
    return fetch_all(
        "SELECT TrainerID, FirstName, LastName, Specialization FROM Trainers ORDER BY FirstName, LastName"
    )


def get_plan_options():
    return fetch_all(
        "SELECT PlanID, PlanName, DurationMonths, Price FROM MembershipPlans ORDER BY Price"
    )


# ---------------------------------------------------------------------------
# Dashboard
# ---------------------------------------------------------------------------
@app.route("/")
def dashboard():
    stats = fetch_one(
        """
        SELECT
            (SELECT COUNT(*) FROM Members) AS total_members,
            (SELECT COUNT(*) FROM Trainers) AS total_trainers,
            (SELECT COUNT(*) FROM Memberships WHERE Status = 'Active') AS active_memberships,
            (SELECT COALESCE(SUM(Amount), 0) FROM Payments WHERE PaymentStatus = 'Paid') AS total_revenue
        """
    )

    recent_payments = fetch_all(
        """
        SELECT
            p.PaymentID,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
            mp.PlanName,
            p.PaymentDate,
            p.Amount,
            p.PaymentMethod,
            p.PaymentStatus
        FROM Payments p
        JOIN Memberships ms ON p.MembershipID = ms.MembershipID
        JOIN Members m ON ms.MemberID = m.MemberID
        JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
        ORDER BY p.PaymentDate DESC, p.PaymentID DESC
        LIMIT 6
        """
    )

    recent_attendance = fetch_all(
        """
        SELECT
            a.AttendanceID,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
            a.AttendanceDate,
            a.CheckInTime,
            a.CheckOutTime
        FROM Attendance a
        JOIN Members m ON a.MemberID = m.MemberID
        ORDER BY a.AttendanceDate DESC, a.AttendanceID DESC
        LIMIT 6
        """
    )

    plan_breakdown = fetch_all(
        """
        SELECT
            mp.PlanID,
            mp.PlanName,
            mp.DurationMonths,
            mp.Price,
            COUNT(ms.MembershipID) AS TotalEnrollments,
            SUM(CASE WHEN ms.Status = 'Active' THEN 1 ELSE 0 END) AS ActiveEnrollments
        FROM MembershipPlans mp
        LEFT JOIN Memberships ms ON mp.PlanID = ms.PlanID
        GROUP BY mp.PlanID, mp.PlanName, mp.DurationMonths, mp.Price
        ORDER BY mp.Price ASC
        """
    )

    return render_template(
        "dashboard.html",
        stats=stats,
        recent_payments=recent_payments,
        recent_attendance=recent_attendance,
        plan_breakdown=plan_breakdown,
    )


# ---------------------------------------------------------------------------
# Members CRUD
# ---------------------------------------------------------------------------
@app.route("/members")
def members():
    search_query = request.args.get("q", "").strip()
    gender_filter = request.args.get("gender", "").strip()

    sql = "SELECT * FROM Members WHERE 1=1"
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND (FirstName LIKE %s OR LastName LIKE %s OR Email LIKE %s OR Phone LIKE %s)"
        params.extend([like_val, like_val, like_val, like_val])
    if gender_filter:
        sql += " AND Gender = %s"
        params.append(gender_filter)

    sql += " ORDER BY MemberID DESC"
    rows = fetch_all(sql, params)

    return render_template(
        "members.html",
        members=rows,
        search_query=search_query,
        gender_filter=gender_filter,
        today=date.today().isoformat(),
    )


def _member_payload():
    first_name = parse_alpha_name("first_name", "First Name")
    last_name = parse_alpha_name("last_name", "Last Name")
    return (
        first_name,
        last_name,
        clean_str("gender"),
        parse_date_str("date_of_birth", "Date of Birth", required=False),
        parse_numeric_digits("phone", "Phone", required=False),
        clean_str("email"),
        parse_date_str("join_date", "Join Date", required=True),
    )


@app.route("/members/add", methods=["POST"])
def add_member():
    def action():
        execute_query(
            """
            INSERT INTO Members (FirstName, LastName, Gender, DateOfBirth, Phone, Email, JoinDate)
            VALUES (%s, %s, %s, %s, %s, %s, %s)
            """,
            _member_payload(),
        )

    return run_db_action(action, "members", "Member added successfully.")


@app.route("/members/edit/<int:member_id>", methods=["POST"])
def edit_member(member_id):
    def action():
        execute_query(
            """
            UPDATE Members
            SET FirstName=%s, LastName=%s, Gender=%s, DateOfBirth=%s, Phone=%s, Email=%s, JoinDate=%s
            WHERE MemberID=%s
            """,
            (*_member_payload(), member_id),
        )

    return run_db_action(action, "members", "Member updated successfully.")


@app.route("/members/delete/<int:member_id>", methods=["POST"])
def delete_member(member_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM Members WHERE MemberID=%s", (member_id,)),
        "members",
        "Member deleted successfully.",
    )


# ---------------------------------------------------------------------------
# Trainers CRUD
# ---------------------------------------------------------------------------
@app.route("/trainers")
def trainers():
    search_query = request.args.get("q", "").strip()
    spec_filter = request.args.get("specialization", "").strip()

    sql = "SELECT * FROM Trainers WHERE 1=1"
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND (FirstName LIKE %s OR LastName LIKE %s OR Email LIKE %s OR Specialization LIKE %s)"
        params.extend([like_val, like_val, like_val, like_val])
    if spec_filter:
        sql += " AND Specialization = %s"
        params.append(spec_filter)

    sql += " ORDER BY TrainerID DESC"
    rows = fetch_all(sql, params)
    specializations = [
        r["Specialization"]
        for r in fetch_all(
            "SELECT DISTINCT Specialization FROM Trainers WHERE Specialization IS NOT NULL AND Specialization <> '' ORDER BY Specialization"
        )
    ]

    return render_template(
        "trainers.html",
        trainers=rows,
        specializations=specializations,
        search_query=search_query,
        spec_filter=spec_filter,
    )


def _trainer_payload():
    first_name = parse_alpha_name("first_name", "First Name")
    last_name = parse_alpha_name("last_name", "Last Name")
    salary = parse_decimal("salary", "Salary", required=False)
    if salary is not None and salary < 0:
        raise ValueError("Salary cannot be negative.")
    return (
        first_name,
        last_name,
        clean_str("specialization"),
        parse_numeric_digits("phone", "Phone", required=False),
        clean_str("email"),
        salary,
    )


@app.route("/trainers/add", methods=["POST"])
def add_trainer():
    def action():
        execute_query(
            """
            INSERT INTO Trainers (FirstName, LastName, Specialization, Phone, Email, Salary)
            VALUES (%s, %s, %s, %s, %s, %s)
            """,
            _trainer_payload(),
        )

    return run_db_action(action, "trainers", "Trainer added successfully.")


@app.route("/trainers/edit/<int:trainer_id>", methods=["POST"])
def edit_trainer(trainer_id):
    def action():
        execute_query(
            """
            UPDATE Trainers
            SET FirstName=%s, LastName=%s, Specialization=%s, Phone=%s, Email=%s, Salary=%s
            WHERE TrainerID=%s
            """,
            (*_trainer_payload(), trainer_id),
        )

    return run_db_action(action, "trainers", "Trainer updated successfully.")


@app.route("/trainers/delete/<int:trainer_id>", methods=["POST"])
def delete_trainer(trainer_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM Trainers WHERE TrainerID=%s", (trainer_id,)),
        "trainers",
        "Trainer deleted successfully.",
    )


# ---------------------------------------------------------------------------
# Membership Plans CRUD
# ---------------------------------------------------------------------------
@app.route("/plans")
def membership_plans():
    search_query = request.args.get("q", "").strip()
    sql = "SELECT * FROM MembershipPlans WHERE 1=1"
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND (PlanName LIKE %s OR Description LIKE %s)"
        params.extend([like_val, like_val])

    sql += " ORDER BY PlanID ASC"
    rows = fetch_all(sql, params)
    return render_template("membership_plans.html", plans=rows, search_query=search_query)


def _plan_payload():
    plan_name = parse_alpha_name("plan_name", "Plan Name")
    duration_months = parse_int("duration_months", "Duration (Months)")
    if duration_months <= 0:
        raise ValueError("Duration (Months) must be greater than 0.")
    price = parse_decimal("price", "Price", required=True)
    if price < 0:
        raise ValueError("Price cannot be negative.")
    return (plan_name, duration_months, price, clean_str("description"))


@app.route("/plans/add", methods=["POST"])
def add_membership_plan():
    def action():
        execute_query(
            """
            INSERT INTO MembershipPlans (PlanName, DurationMonths, Price, Description)
            VALUES (%s, %s, %s, %s)
            """,
            _plan_payload(),
        )

    return run_db_action(action, "membership_plans", "Membership plan added successfully.")


@app.route("/plans/edit/<int:plan_id>", methods=["POST"])
def edit_membership_plan(plan_id):
    def action():
        execute_query(
            """
            UPDATE MembershipPlans
            SET PlanName=%s, DurationMonths=%s, Price=%s, Description=%s
            WHERE PlanID=%s
            """,
            (*_plan_payload(), plan_id),
        )

    return run_db_action(action, "membership_plans", "Membership plan updated successfully.")


@app.route("/plans/delete/<int:plan_id>", methods=["POST"])
def delete_membership_plan(plan_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM MembershipPlans WHERE PlanID=%s", (plan_id,)),
        "membership_plans",
        "Membership plan deleted successfully.",
    )


# ---------------------------------------------------------------------------
# Memberships CRUD
# ---------------------------------------------------------------------------
@app.route("/memberships")
def memberships():
    search_query = request.args.get("q", "").strip()
    status_filter = request.args.get("status", "").strip()

    sql = """
        SELECT
            ms.*,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
            mp.PlanName,
            mp.Price
        FROM Memberships ms
        JOIN Members m ON ms.MemberID = m.MemberID
        JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
        WHERE 1=1
    """
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND (CONCAT(m.FirstName, ' ', m.LastName) LIKE %s OR mp.PlanName LIKE %s)"
        params.extend([like_val, like_val])
    if status_filter:
        sql += " AND ms.Status = %s"
        params.append(status_filter)

    sql += " ORDER BY ms.MembershipID DESC"
    rows = fetch_all(sql, params)

    return render_template(
        "memberships.html",
        memberships=rows,
        member_options=get_member_options(),
        plan_options=get_plan_options(),
        search_query=search_query,
        status_filter=status_filter,
        today=date.today().isoformat(),
    )


def _membership_payload():
    member_id = parse_int("member_id", "Member")
    plan_id = parse_int("plan_id", "Plan")
    start_date = parse_date_str("start_date", "Start Date", required=True)
    end_date = parse_date_str("end_date", "End Date", required=True)
    if end_date < start_date:
        raise ValueError("End Date cannot be earlier than Start Date.")
    status = clean_str("status") or "Active"
    return (member_id, plan_id, start_date, end_date, status)


@app.route("/memberships/add", methods=["POST"])
def add_membership():
    def action():
        execute_query(
            """
            INSERT INTO Memberships (MemberID, PlanID, StartDate, EndDate, Status)
            VALUES (%s, %s, %s, %s, %s)
            """,
            _membership_payload(),
        )

    return run_db_action(action, "memberships", "Membership assigned successfully.")


@app.route("/memberships/edit/<int:membership_id>", methods=["POST"])
def edit_membership(membership_id):
    def action():
        execute_query(
            """
            UPDATE Memberships
            SET MemberID=%s, PlanID=%s, StartDate=%s, EndDate=%s, Status=%s
            WHERE MembershipID=%s
            """,
            (*_membership_payload(), membership_id),
        )

    return run_db_action(action, "memberships", "Membership updated successfully.")


@app.route("/memberships/delete/<int:membership_id>", methods=["POST"])
def delete_membership(membership_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM Memberships WHERE MembershipID=%s", (membership_id,)),
        "memberships",
        "Membership deleted successfully.",
    )


# ---------------------------------------------------------------------------
# Payments CRUD
# ---------------------------------------------------------------------------
@app.route("/payments")
def payments():
    search_query = request.args.get("q", "").strip()
    method_filter = request.args.get("method", "").strip()
    status_filter = request.args.get("status", "").strip()

    sql = """
        SELECT
            p.*,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
            mp.PlanName
        FROM Payments p
        JOIN Memberships ms ON p.MembershipID = ms.MembershipID
        JOIN Members m ON ms.MemberID = m.MemberID
        JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
        WHERE 1=1
    """
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND (CONCAT(m.FirstName, ' ', m.LastName) LIKE %s OR mp.PlanName LIKE %s)"
        params.extend([like_val, like_val])
    if method_filter:
        sql += " AND p.PaymentMethod = %s"
        params.append(method_filter)
    if status_filter:
        sql += " AND p.PaymentStatus = %s"
        params.append(status_filter)

    sql += " ORDER BY p.PaymentDate DESC, p.PaymentID DESC"
    rows = fetch_all(sql, params)
    paid_total = sum(r["Amount"] for r in rows if r["PaymentStatus"] == "Paid")

    membership_options = fetch_all(
        """
        SELECT
            ms.MembershipID,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
            mp.PlanName,
            mp.Price
        FROM Memberships ms
        JOIN Members m ON ms.MemberID = m.MemberID
        JOIN MembershipPlans mp ON ms.PlanID = mp.PlanID
        ORDER BY ms.MembershipID DESC
        """
    )

    return render_template(
        "payments.html",
        payments=rows,
        paid_total=paid_total,
        membership_options=membership_options,
        search_query=search_query,
        method_filter=method_filter,
        status_filter=status_filter,
        today=date.today().isoformat(),
    )


def _payment_payload():
    membership_id = parse_int("membership_id", "Membership")
    payment_date = parse_date_str("payment_date", "Payment Date", required=True)
    amount = parse_decimal("amount", "Amount", required=True)
    if amount <= 0:
        raise ValueError("Amount must be greater than 0.")
    payment_method = clean_str("payment_method")
    payment_status = clean_str("payment_status") or "Paid"
    return (membership_id, payment_date, amount, payment_method, payment_status)


@app.route("/payments/add", methods=["POST"])
def add_payment():
    def action():
        execute_query(
            """
            INSERT INTO Payments (MembershipID, PaymentDate, Amount, PaymentMethod, PaymentStatus)
            VALUES (%s, %s, %s, %s, %s)
            """,
            _payment_payload(),
        )

    return run_db_action(action, "payments", "Payment recorded successfully.")


@app.route("/payments/edit/<int:payment_id>", methods=["POST"])
def edit_payment(payment_id):
    def action():
        execute_query(
            """
            UPDATE Payments
            SET MembershipID=%s, PaymentDate=%s, Amount=%s, PaymentMethod=%s, PaymentStatus=%s
            WHERE PaymentID=%s
            """,
            (*_payment_payload(), payment_id),
        )

    return run_db_action(action, "payments", "Payment updated successfully.")


@app.route("/payments/delete/<int:payment_id>", methods=["POST"])
def delete_payment(payment_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM Payments WHERE PaymentID=%s", (payment_id,)),
        "payments",
        "Payment deleted successfully.",
    )


# ---------------------------------------------------------------------------
# Workout Plans CRUD
# ---------------------------------------------------------------------------
@app.route("/workouts")
def workout_plans():
    search_query = request.args.get("q", "").strip()
    trainer_filter = request.args.get("trainer_id", "").strip()

    sql = """
        SELECT
            w.*,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName,
            CONCAT(t.FirstName, ' ', t.LastName) AS TrainerName
        FROM WorkoutPlans w
        JOIN Members m ON w.MemberID = m.MemberID
        JOIN Trainers t ON w.TrainerID = t.TrainerID
        WHERE 1=1
    """
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND (w.PlanName LIKE %s OR w.Description LIKE %s OR CONCAT(m.FirstName, ' ', m.LastName) LIKE %s)"
        params.extend([like_val, like_val, like_val])
    if trainer_filter:
        sql += " AND w.TrainerID = %s"
        params.append(trainer_filter)

    sql += " ORDER BY w.WorkoutPlanID DESC"
    rows = fetch_all(sql, params)

    return render_template(
        "workout_plans.html",
        workouts=rows,
        member_options=get_member_options(),
        trainer_options=get_trainer_options(),
        search_query=search_query,
        trainer_filter=trainer_filter,
        today=date.today().isoformat(),
    )


def _workout_payload():
    member_id = parse_int("member_id", "Member")
    trainer_id = parse_int("trainer_id", "Trainer")
    plan_name = parse_alpha_name("plan_name", "Plan Name")
    start_date = parse_date_str("start_date", "Start Date", required=False)
    end_date = parse_date_str("end_date", "End Date", required=False)
    if start_date and end_date and end_date < start_date:
        raise ValueError("End Date cannot be earlier than Start Date.")
    return (member_id, trainer_id, plan_name, clean_str("description"), start_date, end_date)


@app.route("/workouts/add", methods=["POST"])
def add_workout_plan():
    def action():
        execute_query(
            """
            INSERT INTO WorkoutPlans (MemberID, TrainerID, PlanName, Description, StartDate, EndDate)
            VALUES (%s, %s, %s, %s, %s, %s)
            """,
            _workout_payload(),
        )

    return run_db_action(action, "workout_plans", "Workout plan added successfully.")


@app.route("/workouts/edit/<int:workout_plan_id>", methods=["POST"])
def edit_workout_plan(workout_plan_id):
    def action():
        execute_query(
            """
            UPDATE WorkoutPlans
            SET MemberID=%s, TrainerID=%s, PlanName=%s, Description=%s, StartDate=%s, EndDate=%s
            WHERE WorkoutPlanID=%s
            """,
            (*_workout_payload(), workout_plan_id),
        )

    return run_db_action(action, "workout_plans", "Workout plan updated successfully.")


@app.route("/workouts/delete/<int:workout_plan_id>", methods=["POST"])
def delete_workout_plan(workout_plan_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM WorkoutPlans WHERE WorkoutPlanID=%s", (workout_plan_id,)),
        "workout_plans",
        "Workout plan deleted successfully.",
    )


# ---------------------------------------------------------------------------
# Attendance CRUD
# ---------------------------------------------------------------------------
@app.route("/attendance")
def attendance():
    search_query = request.args.get("q", "").strip()
    date_filter = request.args.get("date", "").strip()

    sql = """
        SELECT
            a.*,
            CONCAT(m.FirstName, ' ', m.LastName) AS MemberName
        FROM Attendance a
        JOIN Members m ON a.MemberID = m.MemberID
        WHERE 1=1
    """
    params = []

    if search_query:
        like_val = f"%{search_query}%"
        sql += " AND CONCAT(m.FirstName, ' ', m.LastName) LIKE %s"
        params.append(like_val)
    if date_filter:
        sql += " AND a.AttendanceDate = %s"
        params.append(date_filter)

    sql += " ORDER BY a.AttendanceDate DESC, a.CheckInTime DESC, a.AttendanceID DESC"
    rows = fetch_all(sql, params)

    return render_template(
        "attendance.html",
        records=rows,
        member_options=get_member_options(),
        search_query=search_query,
        date_filter=date_filter,
        today=date.today().isoformat(),
    )


def _attendance_payload():
    member_id = parse_int("member_id", "Member")
    attendance_date = parse_date_str("attendance_date", "Attendance Date", required=True)
    check_in = parse_time_str("check_in_time")
    check_out = parse_time_str("check_out_time")
    if check_in and check_out and check_out < check_in:
        raise ValueError("Check-Out Time cannot be earlier than Check-In Time.")
    return (member_id, attendance_date, check_in, check_out)


@app.route("/attendance/add", methods=["POST"])
def add_attendance():
    def action():
        execute_query(
            """
            INSERT INTO Attendance (MemberID, AttendanceDate, CheckInTime, CheckOutTime)
            VALUES (%s, %s, %s, %s)
            """,
            _attendance_payload(),
        )

    return run_db_action(action, "attendance", "Attendance logged successfully.")


@app.route("/attendance/edit/<int:attendance_id>", methods=["POST"])
def edit_attendance(attendance_id):
    def action():
        execute_query(
            """
            UPDATE Attendance
            SET MemberID=%s, AttendanceDate=%s, CheckInTime=%s, CheckOutTime=%s
            WHERE AttendanceID=%s
            """,
            (*_attendance_payload(), attendance_id),
        )

    return run_db_action(action, "attendance", "Attendance updated successfully.")


@app.route("/attendance/delete/<int:attendance_id>", methods=["POST"])
def delete_attendance(attendance_id):
    return run_db_action(
        lambda: execute_query("DELETE FROM Attendance WHERE AttendanceID=%s", (attendance_id,)),
        "attendance",
        "Attendance record deleted successfully.",
    )


if __name__ == "__main__":
    app.run(debug=Config.DEBUG)
