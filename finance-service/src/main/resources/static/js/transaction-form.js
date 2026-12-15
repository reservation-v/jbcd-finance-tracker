const transactionsApi = "/api/transactions";

async function openTransactionForm(onSaved, transaction) {
    const dialog = document.querySelector("#transaction-dialog");
    let categories;
    try {
        const [template, response] = await Promise.all([
            fetch("/fragments/transaction-form.html"),
            fetch("/api/categories")
        ]);
        if (!template.ok || !response.ok) throw new Error();
        const html = await template.text();
        categories = await response.json();
        if (dialog.open) return;
        dialog.innerHTML = html;
    } catch {
        alert("Не удалось загрузить форму. Попробуйте ещё раз.");
        return;
    }

    const form = dialog.querySelector("#transaction-form");
    const fields = form.elements;
    const submitButton = form.querySelector("button[type=submit]");
    const formError = form.querySelector("#form-error");

    function showCategories() {
        const options = categories.filter(category => category.type === fields.type.value)
            .map(category => new Option(category.name, category.id));
        fields.categoryId.replaceChildren(...options);
    }

    fields.type.value = transaction?.category.type || "EXPENSE";
    showCategories();
    if (transaction) {
        form.querySelector("#dialog-title").textContent = "Изменить операцию";
        submitButton.textContent = "Сохранить";
        fields.categoryId.value = transaction.category.id;
        fields.amount.value = transaction.amount.toFixed(2).replace(".", ",");
        fields.transactionDate.value = transaction.transactionDate;
        fields.description.value = transaction.description || "";
    } else {
        const today = new Date();
        today.setMinutes(today.getMinutes() - today.getTimezoneOffset());
        fields.transactionDate.valueAsDate = today;
        const month = new URLSearchParams(location.search).get("month");
        if (month && !fields.transactionDate.value.startsWith(month)) {
            fields.transactionDate.value = month + "-01";
        }
    }

    form.querySelector("fieldset").addEventListener("change", showCategories);
    form.querySelector("#close").addEventListener("click", () => dialog.close());
    form.addEventListener("submit", async event => {
        event.preventDefault();
        const amount = Number(fields.amount.value.replace(",", "."));
        if (amount <= 0) {
            formError.textContent = "Сумма должна быть больше нуля.";
            return;
        }
        const data = {
            categoryId: Number(fields.categoryId.value),
            amount,
            transactionDate: fields.transactionDate.value,
            description: fields.description.value.trim() || null
        };

        submitButton.disabled = true;
        formError.textContent = "";
        try {
            const url = transaction ? `${transactionsApi}/${transaction.id}` : transactionsApi;
            const response = await fetch(url, {
                method: transaction ? "PUT" : "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify(data)
            });
            if (!response.ok) throw new Error();
        } catch {
            formError.textContent = "Не удалось сохранить операцию. Проверьте данные и попробуйте ещё раз.";
            submitButton.disabled = false;
            return;
        }
        dialog.close();
        onSaved(data);
    });
    dialog.showModal();
}
