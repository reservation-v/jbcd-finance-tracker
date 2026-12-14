const api = "/api/categories";
const groups = {
    EXPENSE: document.querySelector("#expenses"),
    INCOME: document.querySelector("#incomes")
};
const addButton = document.querySelector("#add-category");
const dialog = document.querySelector("dialog");
const form = document.querySelector("#category-form");
const submitButton = form.querySelector("button[type=submit]");
const formError = document.querySelector("#form-error");
const colorInput = form.elements.color;

function addRow(category) {
    const list = groups[category.type];
    const row = document.createElement("li");
    const color = document.createElement("code");
    color.textContent = category.color.toUpperCase();
    row.style.setProperty("--color", category.color);
    row.append(category.name, color);
    list.append(row);
    list.parentElement.querySelector("small").textContent = list.childElementCount;
    return row;
}

async function loadCategories() {
    const status = document.querySelector("#load-status");
    try {
        const response = await fetch(api);
        if (!response.ok) {
            throw new Error();
        }
        const categories = await response.json();
        categories.forEach(addRow);
        status.hidden = true;
        document.querySelector("#groups").hidden = false;
        addButton.disabled = false;
    } catch {
        status.textContent = "Не удалось загрузить категории. Обновите страницу.";
    }
}

function showColor() {
    document.querySelector("#color-code").value = colorInput.value.toUpperCase();
}

colorInput.addEventListener("input", showColor);
addButton.addEventListener("click", () => {
    form.reset();
    formError.textContent = "";
    showColor();
    dialog.showModal();
});
document.querySelector("#close").addEventListener("click", () => dialog.close());

form.addEventListener("submit", async event => {
    event.preventDefault();
    const category = Object.fromEntries(new FormData(form));
    category.name = category.name.trim();
    if (!category.name) {
        formError.textContent = "Введите название категории.";
        return;
    }

    submitButton.disabled = true;
    addButton.disabled = true;
    formError.textContent = "";
    try {
        const response = await fetch(api, {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify(category)
        });
        if (response.status === 409) {
            formError.textContent = "Уже есть категория с таким названием и типом.";
            return;
        }
        if (!response.ok) {
            throw new Error();
        }
        const row = addRow(await response.json());
        dialog.close();
        row.scrollIntoView({block: "nearest"});
    } catch {
        formError.textContent = "Не удалось добавить категорию. Попробуйте ещё раз.";
    } finally {
        submitButton.disabled = false;
        addButton.disabled = false;
    }
});

loadCategories();
