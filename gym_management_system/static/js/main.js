document.addEventListener("DOMContentLoaded", () => {
    // Mobile sidebar toggle
    const sidebar = document.getElementById("sidebar");
    const backdrop = document.getElementById("sidebarBackdrop");
    const toggleBtn = document.getElementById("sidebarToggle");

    if (toggleBtn && sidebar && backdrop) {
        const closeSidebar = () => {
            sidebar.classList.remove("show");
            backdrop.classList.remove("show");
        };

        toggleBtn.addEventListener("click", () => {
            sidebar.classList.toggle("show");
            backdrop.classList.toggle("show");
        });

        backdrop.addEventListener("click", closeSidebar);
    }

    // Bootstrap form validation (trim text inputs before checking pattern/required)
    document.querySelectorAll(".needs-validation").forEach((form) => {
        form.addEventListener("submit", (event) => {
            form.querySelectorAll('input[type="text"], input[type="email"], textarea').forEach((el) => {
                el.value = el.value.trim();
            });
            if (!form.checkValidity()) {
                event.preventDefault();
                event.stopPropagation();
            }
            form.classList.add("was-validated");
        });
    });

    // Reusable Delete Confirmation Modal
    const deleteModalEl = document.getElementById("deleteConfirmModal");
    if (deleteModalEl) {
        const deleteForm = document.getElementById("deleteConfirmForm");
        const deleteLabel = document.getElementById("deleteConfirmLabel");

        deleteModalEl.addEventListener("show.bs.modal", (event) => {
            const button = event.relatedTarget;
            if (!button) return;
            const actionUrl = button.getAttribute("data-delete-url");
            const itemName = button.getAttribute("data-delete-name") || "this record";
            if (deleteForm && actionUrl) {
                deleteForm.setAttribute("action", actionUrl);
            }
            if (deleteLabel) {
                deleteLabel.textContent = itemName;
            }
        });
    }

    // Generic Edit Modal population from data-edit-* attributes
    document.querySelectorAll("[data-edit-modal]").forEach((btn) => {
        btn.addEventListener("click", () => {
            const modalSelector = btn.getAttribute("data-edit-modal");
            const modalEl = document.querySelector(modalSelector);
            if (!modalEl) return;

            const form = modalEl.querySelector("form");
            const actionUrl = btn.getAttribute("data-action-url");
            if (form && actionUrl) {
                form.setAttribute("action", actionUrl);
                form.classList.remove("was-validated");
            }

            Array.from(btn.attributes).forEach((attr) => {
                if (attr.name.startsWith("data-field-")) {
                    const fieldName = attr.name.replace("data-field-", "");
                    const input = modalEl.querySelector(`[name="${fieldName}"]`);
                    if (input) {
                        input.value = attr.value;
                    }
                }
            });
        });
    });

    // Auto-calculate Membership EndDate from Plan DurationMonths and StartDate
    document.querySelectorAll("[data-membership-form]").forEach((form) => {
        const planSelect = form.querySelector('select[name="plan_id"]');
        const startInput = form.querySelector('input[name="start_date"]');
        const endInput = form.querySelector('input[name="end_date"]');

        const updateEndDate = () => {
            if (!planSelect || !startInput || !endInput) return;
            const selectedOption = planSelect.options[planSelect.selectedIndex];
            const months = parseInt(selectedOption?.getAttribute("data-months") || "0", 10);
            if (!startInput.value || !months) return;

            const startDate = new Date(startInput.value + "T00:00:00");
            if (Number.isNaN(startDate.getTime())) return;
            startDate.setMonth(startDate.getMonth() + months);
            const yyyy = startDate.getFullYear();
            const mm = String(startDate.getMonth() + 1).padStart(2, "0");
            const dd = String(startDate.getDate()).padStart(2, "0");
            endInput.value = `${yyyy}-${mm}-${dd}`;
        };

        if (planSelect && startInput) {
            planSelect.addEventListener("change", updateEndDate);
            startInput.addEventListener("change", updateEndDate);
        }
    });

    // Prefill Payment Amount from selected Membership's plan price (only on Add Payment form)
    const addPaymentForm = document.querySelector("[data-payment-add-form]");
    if (addPaymentForm) {
        const membershipSelect = addPaymentForm.querySelector('select[name="membership_id"]');
        const amountInput = addPaymentForm.querySelector('input[name="amount"]');
        if (membershipSelect && amountInput) {
            membershipSelect.addEventListener("change", () => {
                const selectedOption = membershipSelect.options[membershipSelect.selectedIndex];
                const price = selectedOption?.getAttribute("data-price");
                if (price) {
                    amountInput.value = price;
                }
            });
        }
    }
});
