const api = "/api/transactions";
const query = new URLSearchParams(location.search);
const filters = document.querySelector("#filters");
const addButton = document.querySelector("#add-transaction");
const dialog = document.querySelector("dialog");
const form = document.querySelector("#transaction-form");
const fields = form.elements;
const submitButton = form.querySelector("button[type=submit]");
const formError = document.querySelector("#form-error");
const rubles = new Intl.NumberFormat("ru-RU", {style: "currency", currency: "RUB"});
let categories = [];
let editingId = null;

filters.elements.from.value = query.get("from") || "";
filters.elements.to.value = query.get("to") || "";
filters.addEventListener("input", () => {
    filters.elements.to.min = filters.elements.from.value || "0001-01-01";
});

function pageUrl(number) {
    const params = new URLSearchParams(query);
    params.set("page", number);
    return "?" + params;
}

function addRow(transaction) {
    const row = document.querySelector("#transaction-row").content.cloneNode(true);
    const {category, amount, description, transactionDate} = transaction;
    const date = transactionDate.split("-").reverse().join(".");
    const income = category.type === "INCOME";
    const sum = (income ? "+" : "−") + rubles.format(amount);

    row.querySelector(".date").textContent = date;
    const tag = row.querySelector(".tag");
    tag.style.setProperty("--color", category.color);
    tag.textContent = category.name;
    row.querySelector(".description").textContent = description;
    const value = row.querySelector(".amount");
    value.classList.add(income ? "income" : "expense");
    value.textContent = sum;

    row.querySelector(".edit").addEventListener("click", () => openForm(transaction));
    row.querySelector(".delete").addEventListener("click", async () => {
        if (!confirm(`Удалить операцию «${category.name}» за ${date} на ${sum}?`)) return;
        try {
            const response = await fetch(`${api}/${transaction.id}`, {method: "DELETE"});
            if (!response.ok) throw new Error();
            location.reload();
        } catch {
            alert("Не удалось удалить операцию. Обновите страницу и попробуйте ещё раз.");
        }
    });
    document.querySelector("tbody").append(row);
}

function showPage({content, number, size, totalElements, totalPages}) {
    const status = document.querySelector("#load-status");
    if (number > 0 && number >= totalPages) {
        location.replace(pageUrl(Math.max(0, totalPages - 1)));
        return;
    }
    if (!content.length) {
        const filtered = query.get("from") || query.get("to");
        const title = document.createElement("strong");
        title.textContent = filtered ? "За этот период операций нет" : "Пока нет операций";
        status.replaceChildren(title, filtered ? "Выберите другие даты или сбросьте фильтр." :
            "Нажмите «Новая операция», чтобы добавить доход или расход.");
        return;
    }
    content.forEach(addRow);
    status.hidden = true;
    document.querySelector("table").hidden = false;

    const start = number * size;
    document.querySelector("#range").textContent = `${start + 1}–${start + content.length} из ${totalElements}`;
    const previous = document.querySelector("#previous");
    const next = document.querySelector("#next");
    previous.hidden = number === 0;
    next.hidden = number + 1 === totalPages;
    previous.href = pageUrl(number - 1);
    next.href = pageUrl(number + 1);
    document.querySelector(".pagination").hidden = totalPages <= 1;
}

async function loadHistory() {
    try {
        const [history, list] = await Promise.all([fetch(api + "?" + query), fetch("/api/categories")]);
        if (!history.ok || !list.ok) throw new Error();
        categories = await list.json();
        showPage(await history.json());
        addButton.disabled = false;
        if (location.hash === "#new") {
            window.history.replaceState(null, "", location.pathname + location.search);
            openForm();
        }
    } catch {
        document.querySelector("#load-status").textContent =
            "Не удалось загрузить историю. Проверьте даты или обновите страницу.";
    }
}

function showCategories() {
    const options = categories.filter(category => category.type === fields.type.value)
        .map(category => new Option(category.name, category.id));
    fields.categoryId.replaceChildren(...options);
}

function openForm(transaction) {
    editingId = transaction?.id;
    form.reset();
    formError.textContent = "";
    document.querySelector("#dialog-title").textContent = transaction ? "Изменить операцию" : "Новая операция";
    submitButton.textContent = transaction ? "Сохранить" : "Добавить операцию";
    fields.type.value = transaction?.category.type || "EXPENSE";
    showCategories();
    if (transaction) {
        fields.categoryId.value = transaction.category.id;
        fields.amount.value = transaction.amount.toFixed(2).replace(".", ",");
        fields.transactionDate.value = transaction.transactionDate;
        fields.description.value = transaction.description || "";
    } else {
        const today = new Date();
        today.setMinutes(today.getMinutes() - today.getTimezoneOffset());
        fields.transactionDate.valueAsDate = today;
    }
    dialog.showModal();
}

form.querySelector("fieldset").addEventListener("change", showCategories);
addButton.addEventListener("click", () => openForm());
document.querySelector("#close").addEventListener("click", () => dialog.close());

form.addEventListener("submit", async event => {
    event.preventDefault();
    const amount = Number(fields.amount.value.replace(",", "."));
    if (amount <= 0) {
        formError.textContent = "Сумма должна быть больше нуля.";
        return;
    }
    const transaction = {
        categoryId: Number(fields.categoryId.value),
        amount,
        transactionDate: fields.transactionDate.value,
        description: fields.description.value.trim() || null
    };

    submitButton.disabled = true;
    formError.textContent = "";
    try {
        const response = await fetch(editingId ? `${api}/${editingId}` : api, {
            method: editingId ? "PUT" : "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(transaction)
        });
        if (!response.ok) throw new Error();
        if (editingId) {
            location.reload();
        } else {
            const from = query.get("from");
            const to = query.get("to");
            const date = transaction.transactionDate;
            location.replace((from && date < from) || (to && date > to) ? "/history.html" : pageUrl(0));
        }
    } catch {
        formError.textContent = "Не удалось сохранить операцию. Проверьте данные и попробуйте ещё раз.";
        submitButton.disabled = false;
    }
});

loadHistory();
