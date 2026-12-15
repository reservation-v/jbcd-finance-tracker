const query = new URLSearchParams(location.search);
const filters = document.querySelector("#filters");
const rubles = new Intl.NumberFormat("ru-RU", {style: "currency", currency: "RUB"});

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

    row.querySelector(".edit").addEventListener("click", () => {
        openTransactionForm(() => location.reload(), transaction);
    });
    row.querySelector(".delete").addEventListener("click", async () => {
        if (!confirm(`Удалить операцию «${category.name}» за ${date} на ${sum}?`)) return;
        try {
            const response = await fetch(`${transactionsApi}/${transaction.id}`, {method: "DELETE"});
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
        const response = await fetch(transactionsApi + "?" + query);
        if (!response.ok) throw new Error();
        showPage(await response.json());
        if (location.hash === "#new") {
            window.history.replaceState(null, "", location.pathname + location.search);
            addTransaction();
        }
    } catch {
        document.querySelector("#load-status").textContent =
            "Не удалось загрузить историю. Проверьте даты или обновите страницу.";
    }
}

function addTransaction() {
    openTransactionForm(({transactionDate}) => {
        const from = query.get("from");
        const to = query.get("to");
        const outsidePeriod = (from && transactionDate < from) || (to && transactionDate > to);
        location.replace(outsidePeriod ? "/history" : pageUrl(0));
    });
}

document.querySelector("#add-transaction").addEventListener("click", addTransaction);
loadHistory();
