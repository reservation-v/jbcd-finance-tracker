const month = document.querySelector("#month");
const year = document.querySelector("#year");
const previous = document.querySelector("#previous");
const next = document.querySelector("#next");
const balance = document.querySelector("#balance");
const statusMessage = document.querySelector("#load-status");
const rubles = new Intl.NumberFormat("ru-RU", {style: "currency", currency: "RUB"});
const selected = new Date();
selected.setDate(1);

const initial = new URLSearchParams(location.search).get("month");
if (/^(?!0000)\d{4}-(0[1-9]|1[0-2])$/.test(initial)) {
    const [y, m] = initial.split("-");
    selected.setFullYear(Number(y), Number(m) - 1);
}

async function loadSummary() {
    month.selectedIndex = selected.getMonth();
    year.value = selected.getFullYear();
    const period = year.value.padStart(4, "0") + "-" + String(month.selectedIndex + 1).padStart(2, "0");
    previous.disabled = period === "0001-01";
    next.disabled = period === "9999-12";
    history.replaceState(null, "", "?month=" + period);

    const lastDay = new Date(selected);
    lastDay.setMonth(selected.getMonth() + 1, 0);
    document.querySelector("#month-history").href =
        `/history?from=${period}-01&to=${period}-${lastDay.getDate()}`;

    loadCharts(period);

    try {
        const response = await fetch("/api/summary?month=" + period);
        if (!response.ok) throw new Error();
        const summary = await response.json();
        if (location.search !== "?month=" + period) return;
        balance.textContent = rubles.format(summary.balance);
        balance.style.setProperty("--length", balance.textContent.length);
        document.querySelector("#income").textContent = rubles.format(summary.income);
        document.querySelector("#expenses").textContent = rubles.format(summary.expenses);
        statusMessage.hidden = true;
    } catch {
        if (location.search !== "?month=" + period) return;
        document.querySelectorAll("#summary strong").forEach(value => value.textContent = "—");
        statusMessage.textContent = "Не удалось загрузить сводку. Обновите страницу.";
        statusMessage.hidden = false;
    }
}

function changeMonth(offset) {
    if (!year.reportValidity()) return;
    selected.setFullYear(Number(year.value), month.selectedIndex + offset);
    loadSummary();
}

document.querySelector("#add-transaction").addEventListener("click", () => openTransactionForm(loadSummary));
previous.addEventListener("click", () => changeMonth(-1));
next.addEventListener("click", () => changeMonth(1));
document.querySelector("#period").addEventListener("change", () => changeMonth(0));
document.querySelector("#period").addEventListener("submit", event => {
    event.preventDefault();
    year.blur();
});
window.addEventListener("pageshow", loadSummary);
