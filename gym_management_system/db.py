from contextlib import contextmanager
import mysql.connector
from mysql.connector import errorcode
from config import Config


@contextmanager
def get_db_cursor(dictionary=True, commit=False):
    """Context manager yielding a MySQL cursor and closing connection cleanly."""
    conn = mysql.connector.connect(**Config.db_config())
    cursor = conn.cursor(dictionary=dictionary)
    try:
        yield cursor
        if commit:
            conn.commit()
    except Exception:
        if commit:
            conn.rollback()
        raise
    finally:
        cursor.close()
        conn.close()


def fetch_all(query, params=None):
    """Execute a SELECT query and return all rows as dictionaries."""
    with get_db_cursor(dictionary=True, commit=False) as cursor:
        cursor.execute(query, params or ())
        return cursor.fetchall()


def fetch_one(query, params=None):
    """Execute a SELECT query and return a single row as a dictionary."""
    with get_db_cursor(dictionary=True, commit=False) as cursor:
        cursor.execute(query, params or ())
        return cursor.fetchone()


def execute_query(query, params=None):
    """Execute an INSERT, UPDATE, or DELETE statement and return lastrowid."""
    with get_db_cursor(dictionary=False, commit=True) as cursor:
        cursor.execute(query, params or ())
        return cursor.lastrowid


_CHECK_CONSTRAINT_MESSAGES = {
    "chk_members_firstname_alpha": "First Name must contain only alphabets (no numbers or special characters).",
    "chk_members_lastname_alpha": "Last Name must contain only alphabets (no numbers or special characters).",
    "chk_members_phone_numeric": "Phone must contain only numerical digits.",
    "chk_trainers_firstname_alpha": "First Name must contain only alphabets (no numbers or special characters).",
    "chk_trainers_lastname_alpha": "Last Name must contain only alphabets (no numbers or special characters).",
    "chk_trainers_phone_numeric": "Phone must contain only numerical digits.",
    "chk_trainers_salary_nonneg": "Salary cannot be negative.",
    "chk_plans_name_alpha": "Plan Name must contain only alphabets (no numbers or special characters).",
    "chk_plans_duration_pos": "Duration (Months) must be greater than 0.",
    "chk_plans_price_nonneg": "Price / Fee cannot be negative.",
    "chk_memberships_dates": "End Date cannot be earlier than Start Date.",
    "chk_payments_amount_pos": "Payment Amount / Fee must be greater than 0.",
    "chk_workout_name_alpha": "Plan Name must contain only alphabets (no numbers or special characters).",
    "chk_workout_dates": "End Date cannot be earlier than Start Date.",
    "chk_attendance_times": "Check-Out Time cannot be earlier than Check-In Time.",
}


def format_db_error(err):
    """Convert MySQL driver errors into clear user-facing messages."""
    errno = getattr(err, "errno", None)
    msg = err.msg if hasattr(err, "msg") else str(err)
    if errno == errorcode.ER_DUP_ENTRY:
        return "A record with this unique value (such as Email) already exists."
    if errno == errorcode.ER_ROW_IS_REFERENCED_2:
        return (
            "Cannot delete this record because other records "
            "(such as memberships, payments, workout plans, or attendance) depend on it."
        )
    if errno == errorcode.ER_NO_REFERENCED_ROW_2:
        return "The selected related record does not exist."
    if errno == 3819:  # ER_CHECK_CONSTRAINT_VIOLATED
        for constraint_name, friendly_msg in _CHECK_CONSTRAINT_MESSAGES.items():
            if constraint_name in msg:
                return friendly_msg
        return "One or more values violate database validation constraints."
    if errno in (errorcode.ER_TRUNCATED_WRONG_VALUE_FOR_FIELD, errorcode.ER_WARN_DATA_OUT_OF_RANGE):
        return "Please enter valid numerical data for number fields."
    return f"Database error: {msg}"
