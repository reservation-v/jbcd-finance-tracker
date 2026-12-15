const analyticsUrl = `http://${location.hostname}:8081/api/analytics`;
const percent = new Intl.NumberFormat("ru-RU", {maximumFractionDigits: 2});
const compact = new Intl.NumberFormat("ru-RU", {notation: "compact"});
let chartRequests;

function monthLabel(period) {
    const [year, number] = period.split("-");
    return month.options[Number(number) - 1].text + " " + year;
}

function loadCharts(period) {
    chartRequests?.abort();
    chartRequests = new AbortController();
    loadReport("categories", period, drawCategories, chartRequests.signal);
    loadReport("monthly", period, drawMonthly, chartRequests.signal);
}

async function loadReport(name, period, draw, signal) {
    const section = document.getElementById(name);
    const status = section.querySelector("[role=status]");
    const chart = section.querySelector("div");
    const canvas = section.querySelector("canvas");
    const caption = section.querySelector(".period");

    chart.hidden = true;
    status.hidden = false;
    status.textContent = "Загружаем данные…";
    caption.textContent = monthLabel(period);
    try {
        Chart.getChart(canvas)?.destroy();
        const response = await fetch(`${analyticsUrl}/${name}?month=${period}`, {signal});
        if (!response.ok) throw new Error();
        const rows = await response.json();
        if (signal.aborted) return;

        if (name === "monthly") {
            caption.textContent = monthLabel(rows[0].month) + " — " + monthLabel(period);
            if (rows.every(row => row.income === 0 && row.expenses === 0)) {
                status.textContent = "За эти шесть месяцев операций нет.";
                return;
            }
        } else if (!rows.length) {
            status.textContent = "В этом месяце расходов нет.";
            return;
        }
        chart.hidden = false;
        draw(canvas, rows);
        status.hidden = true;
    } catch {
        if (signal.aborted) return;
        chart.hidden = true;
        status.textContent = "Не удалось загрузить график. Обновите страницу.";
    }
}

function drawCategories(canvas, rows) {
    const list = document.querySelector("#categories ul");
    list.replaceChildren();
    for (const {category, amount, percentage} of rows) {
        const item = document.createElement("li");
        item.style.setProperty("--color", category.color);
        const label = document.createElement("div");
        const sum = document.createElement("span");
        sum.textContent = rubles.format(amount);
        label.append(category.name, sum);
        const share = document.createElement("strong");
        share.textContent = percent.format(percentage) + " %";
        item.append(label, share);
        list.append(item);
    }

    new Chart(canvas, {
        type: "pie",
        data: {
            labels: rows.map(row => row.category.name),
            datasets: [{
                data: rows.map(row => row.amount),
                backgroundColor: rows.map(row => row.category.color)
            }]
        },
        options: {
            animation: false,
            maintainAspectRatio: false,
            plugins: {
                legend: {display: false},
                tooltip: {callbacks: {label: item => rubles.format(item.raw)}}
            }
        }
    });
}

function drawMonthly(canvas, rows) {
    const labels = rows.map(row => monthLabel(row.month));
    canvas.setAttribute("aria-label", rows.map((row, i) =>
        `${labels[i]}, доходы ${rubles.format(row.income)}, расходы ${rubles.format(row.expenses)}`
    ).join(". "));

    new Chart(canvas, {
        type: "bar",
        data: {
            labels: labels.map(label => label.slice(0, 3)),
            datasets: [
                {label: "Доходы", data: rows.map(row => row.income), backgroundColor: "#23a885"},
                {label: "Расходы", data: rows.map(row => row.expenses), backgroundColor: "#e45772"}
            ]
        },
        options: {
            animation: false,
            maintainAspectRatio: false,
            interaction: {mode: "index", intersect: false},
            elements: {bar: {borderRadius: 4}},
            scales: {
                x: {grid: {display: false}},
                y: {beginAtZero: true, ticks: {maxTicksLimit: 6, callback: value => compact.format(value) + " ₽"}}
            },
            plugins: {
                legend: {position: "bottom", labels: {usePointStyle: true, boxHeight: 8, padding: 18}},
                tooltip: {callbacks: {
                    title: items => labels[items[0].dataIndex],
                    label: item => item.dataset.label + " " + rubles.format(item.raw)
                }}
            }
        }
    });
}
