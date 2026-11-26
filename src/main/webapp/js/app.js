import { api } from "./api.js";

const elements = {
    tabs: [...document.querySelectorAll('[role="tab"]')],
    panels: {
        catalog: document.getElementById("panel-catalog"),
        authors: document.getElementById("panel-authors"),
        categories: document.getElementById("panel-categories")
    },
    primaryAction: document.getElementById("primary-action"),
    addBook: document.getElementById("add-book-button"),
    addAuthor: document.getElementById("add-author-button"),
    addCategory: document.getElementById("add-category-button"),
    search: document.getElementById("book-search"),
    categoryFilter: document.getElementById("category-filter"),
    booksBody: document.getElementById("books-table-body"),
    booksEmpty: document.getElementById("books-empty"),
    resultsCount: document.getElementById("results-count"),
    authorsGrid: document.getElementById("authors-grid"),
    authorsEmpty: document.getElementById("authors-empty"),
    categoriesGrid: document.getElementById("categories-grid"),
    categoriesEmpty: document.getElementById("categories-empty"),
    loading: document.getElementById("loading-message"),
    bookDialog: document.getElementById("book-dialog"),
    bookForm: document.getElementById("book-form"),
    bookDialogTitle: document.getElementById("book-dialog-title"),
    bookAuthor: document.getElementById("book-author"),
    bookCategoryOptions: document.getElementById("book-category-options"),
    authorDialog: document.getElementById("author-dialog"),
    authorForm: document.getElementById("author-form"),
    authorDialogTitle: document.getElementById("author-dialog-title"),
    categoryDialog: document.getElementById("category-dialog"),
    categoryForm: document.getElementById("category-form"),
    categoryDialogTitle: document.getElementById("category-dialog-title"),
    toastRegion: document.getElementById("toast-region"),
    kpiBooks: document.getElementById("kpi-books"),
    kpiValue: document.getElementById("kpi-value"),
    kpiLowStock: document.getElementById("kpi-low-stock"),
    today: document.getElementById("today-label")
};

const state = { books: [], summaryBooks: [], authors: [], categories: [] };
const moneyFormatter = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });
let searchTimer;

function element(tagName, className, text) {
    const node = document.createElement(tagName);
    if (className) {
        node.className = className;
    }
    if (text !== undefined && text !== null) {
        node.textContent = String(text);
    }
    return node;
}

function makeButton(text, className, ariaLabel, onClick) {
    const button = element("button", className, text);
    button.type = "button";
    if (ariaLabel) {
        button.setAttribute("aria-label", ariaLabel);
    }
    button.addEventListener("click", onClick);
    return button;
}

function showToast(message, status = 0) {
    const toast = element("div", "toast", message);
    toast.dataset.status = String(status);
    toast.setAttribute("role", "status");
    elements.toastRegion.append(toast);
    window.setTimeout(() => toast.remove(), 6000);
}

function setLoading(isLoading) {
    elements.loading.hidden = !isLoading;
    elements.loading.classList.toggle("is-loading", isLoading);
}

function activateTab(tabName, moveFocus = false) {
    for (const tab of elements.tabs) {
        const active = tab.dataset.tab === tabName;
        tab.classList.toggle("is-active", active);
        tab.setAttribute("aria-selected", String(active));
        tab.tabIndex = active ? 0 : -1;
        elements.panels[tab.dataset.tab].hidden = !active;
    }
    const actionLabels = {
        catalog: "＋ Nuevo libro",
        authors: "＋ Nuevo autor",
        categories: "＋ Nueva categoría"
    };
    elements.primaryAction.replaceChildren(document.createTextNode(actionLabels[tabName]));
    if (moveFocus) {
        elements.tabs.find(tab => tab.dataset.tab === tabName)?.focus();
    }
}

function updateKpis() {
    elements.kpiBooks.textContent = String(state.summaryBooks.length);
    const inventoryValue = state.summaryBooks.reduce((total, book) =>
        total + Number(book.price || 0) * Number(book.stock || 0), 0);
    elements.kpiValue.textContent = moneyFormatter.format(inventoryValue);
    elements.kpiLowStock.textContent = String(state.summaryBooks.filter(book => Number(book.stock) < 5).length);
}

function createCategoryBadges(categories = []) {
    const wrapper = element("div", "category-badges");
    if (categories.length === 0) {
        wrapper.append(element("span", "book-author", "Sin categoría"));
        return wrapper;
    }
    for (const category of categories) {
        wrapper.append(element("span", "category-badge", category.name));
    }
    return wrapper;
}

function renderBooks(updateSummary = true) {
    elements.booksBody.replaceChildren();
    elements.booksEmpty.hidden = state.books.length !== 0;
    elements.resultsCount.textContent = `${state.books.length} ${state.books.length === 1 ? "libro" : "libros"}`;

    for (const book of state.books) {
        const row = document.createElement("tr");

        const titleCell = document.createElement("td");
        titleCell.append(element("span", "book-title", book.title));
        titleCell.append(element("span", "book-author", book.authorName || "Autor desconocido"));
        row.append(titleCell);

        const isbnCell = element("td", "book-isbn", book.isbn);
        row.append(isbnCell);
        row.append(element("td", "book-price", moneyFormatter.format(Number(book.price))));

        const stockCell = element("td", "stock-cell");
        const stockCount = element("span", `stock-count${Number(book.stock) < 5 ? " is-low" : ""}`, book.stock);
        stockCount.setAttribute("aria-label", `Stock: ${book.stock}`);
        const stockActions = element("span", "stock-actions");
        stockActions.append(makeButton("−", "stock-button", `Reducir stock de ${book.title}`,
            () => changeStock(book, -1)));
        stockActions.append(makeButton("+", "stock-button", `Aumentar stock de ${book.title}`,
            () => changeStock(book, 1)));
        stockActions.firstElementChild.disabled = Number(book.stock) <= 0;
        stockCell.append(stockCount, stockActions);
        row.append(stockCell);

        const categoriesCell = document.createElement("td");
        categoriesCell.append(createCategoryBadges(book.categories || []));
        row.append(categoriesCell);

        const actionsCell = document.createElement("td");
        const actions = element("div", "row-actions");
        actions.append(makeButton("Editar", "text-button", `Editar ${book.title}`, () => openBookDialog(book)));
        actions.append(makeButton("Eliminar", "text-button text-button-danger", `Eliminar ${book.title}`,
            () => deleteBook(book)));
        actionsCell.append(actions);
        row.append(actionsCell);
        elements.booksBody.append(row);
    }
    if (updateSummary) {
        updateKpis();
    }
}

function renderAuthors() {
    elements.authorsGrid.replaceChildren();
    elements.authorsEmpty.hidden = state.authors.length !== 0;
    for (const author of state.authors) {
        const card = element("article", "entity-card");
        card.append(element("h3", "", author.name));
        const details = [author.nationality, author.birthYear ? `Nacimiento: ${author.birthYear}` : null]
            .filter(Boolean).join(" · ");
        card.append(element("p", "", details || "Sin información adicional."));
        const actions = element("div", "entity-actions");
        actions.append(makeButton("Editar", "text-button", `Editar a ${author.name}`,
            () => openAuthorDialog(author)));
        actions.append(makeButton("Eliminar", "text-button text-button-danger", `Eliminar a ${author.name}`,
            () => deleteAuthor(author)));
        card.append(actions);
        elements.authorsGrid.append(card);
    }
}

function renderCategories() {
    elements.categoriesGrid.replaceChildren();
    elements.categoriesEmpty.hidden = state.categories.length !== 0;
    for (const category of state.categories) {
        const card = element("article", "entity-card");
        card.append(element("h3", "", category.name));
        const description = element("p", "entity-description", category.description || "Sin descripción.");
        card.append(description);
        const actions = element("div", "entity-actions");
        actions.append(makeButton("Eliminar", "text-button text-button-danger", `Eliminar ${category.name}`,
            () => deleteCategory(category)));
        card.append(actions);
        elements.categoriesGrid.append(card);
    }
}

function populateCategoryFilter() {
    const selected = elements.categoryFilter.value;
    elements.categoryFilter.replaceChildren();
    const allOption = element("option", "", "Todas las categorías");
    allOption.value = "";
    elements.categoryFilter.append(allOption);
    for (const category of state.categories) {
        const option = element("option", "", category.name);
        option.value = String(category.id);
        elements.categoryFilter.append(option);
    }
    elements.categoryFilter.value = state.categories.some(category => String(category.id) === selected) ? selected : "";
}

async function refreshBooks() {
    setLoading(true);
    try {
        state.books = await api.getBooks(elements.search.value.trim(), elements.categoryFilter.value);
        renderBooks(false);
    } catch {
        state.books = [];
        renderBooks(false);
    } finally {
        setLoading(false);
    }
}

async function refreshAll() {
    setLoading(true);
    try {
        const [books, authors, categories] = await Promise.all([
            api.getBooks(), api.getAuthors(), api.getCategories()
        ]);
        state.summaryBooks = books;
        state.authors = authors;
        state.categories = categories;
        populateCategoryFilter();
        const query = elements.search.value.trim();
        const categoryId = elements.categoryFilter.value;
        state.books = query || categoryId ? await api.getBooks(query, categoryId) : books;
        renderBooks(false);
        updateKpis();
        renderAuthors();
        renderCategories();
    } catch {
        state.books = [];
        state.summaryBooks = [];
        state.authors = [];
        state.categories = [];
        renderBooks(false);
        updateKpis();
        renderAuthors();
        renderCategories();
    } finally {
        setLoading(false);
    }
}

function fillBookRelations(selectedAuthorId, selectedCategoryIds = []) {
    elements.bookAuthor.replaceChildren();
    const authorPlaceholder = element("option", "", "Selecciona un autor");
    authorPlaceholder.value = "";
    authorPlaceholder.disabled = true;
    authorPlaceholder.selected = !selectedAuthorId;
    elements.bookAuthor.append(authorPlaceholder);
    for (const author of state.authors) {
        const option = element("option", "", author.name);
        option.value = String(author.id);
        option.selected = Number(selectedAuthorId) === Number(author.id);
        elements.bookAuthor.append(option);
    }

    elements.bookCategoryOptions.replaceChildren();
    for (const category of state.categories) {
        const label = element("label", "checkbox-option");
        const checkbox = document.createElement("input");
        checkbox.type = "checkbox";
        checkbox.name = "categoryIds";
        checkbox.value = String(category.id);
        checkbox.checked = selectedCategoryIds.includes(Number(category.id));
        label.append(checkbox, document.createTextNode(category.name));
        elements.bookCategoryOptions.append(label);
    }
}

function openBookDialog(book = null) {
    elements.bookForm.reset();
    elements.bookForm.dataset.bookId = book ? String(book.id) : "";
    elements.bookDialogTitle.textContent = book ? "Editar libro" : "Añadir libro";
    elements.bookForm.elements.title.value = book?.title || "";
    elements.bookForm.elements.isbn.value = book?.isbn || "";
    elements.bookForm.elements.price.value = book?.price ?? "";
    elements.bookForm.elements.stock.value = book?.stock ?? 0;
    elements.bookForm.elements.publishedYear.value = book?.publishedYear ?? "";
    elements.bookForm.elements.synopsis.value = book?.synopsis || "";
    fillBookRelations(book?.authorId, (book?.categories || []).map(category => Number(category.id)));
    elements.bookDialog.showModal();
    elements.bookForm.elements.title.focus();
}

function openNewBookDialog() {
    openBookDialog();
}

function openAuthorDialog(author = null) {
    elements.authorForm.reset();
    elements.authorForm.dataset.authorId = author ? String(author.id) : "";
    elements.authorDialogTitle.textContent = author ? "Editar autor" : "Añadir autor";
    elements.authorForm.elements.name.value = author?.name || "";
    elements.authorForm.elements.nationality.value = author?.nationality || "";
    elements.authorForm.elements.birthYear.value = author?.birthYear ?? "";
    elements.authorDialog.showModal();
    elements.authorForm.elements.name.focus();
}

function openNewAuthorDialog() {
    openAuthorDialog();
}

function openNewCategoryDialog(categoryType = "category") {
    elements.categoryForm.reset();
    elements.categoryForm.dataset.categoryType = categoryType;
    elements.categoryDialogTitle.textContent = categoryType === "genre" ? "Añadir género" : "Añadir categoría";
    elements.categoryForm.querySelector('button[type="submit"]').textContent =
        categoryType === "genre" ? "Guardar género" : "Guardar categoría";
    elements.categoryDialog.showModal();
    elements.categoryForm.elements.name.focus();
}

async function saveBook(event) {
    event.preventDefault();
    const selectedCategories = [...elements.bookCategoryOptions.querySelectorAll('input[name="categoryIds"]:checked')]
        .map(input => Number(input.value));
    const book = {
        isbn: elements.bookForm.elements.isbn.value.trim(),
        title: elements.bookForm.elements.title.value.trim(),
        synopsis: elements.bookForm.elements.synopsis.value.trim(),
        price: Number(elements.bookForm.elements.price.value),
        stock: Number(elements.bookForm.elements.stock.value),
        publishedYear: elements.bookForm.elements.publishedYear.value
            ? Number(elements.bookForm.elements.publishedYear.value) : null,
        authorId: Number(elements.bookForm.elements.authorId.value),
        categoryIds: selectedCategories
    };
    const id = elements.bookForm.dataset.bookId;
    try {
        if (id) {
            await api.updateBook(id, book);
            showToast("Libro actualizado correctamente.", 200);
        } else {
            await api.createBook(book);
            showToast("Libro añadido correctamente.", 201);
        }
        elements.bookDialog.close();
        await refreshAll();
    } catch {
        return;
    }
}

async function saveAuthor(event) {
    event.preventDefault();
    const author = {
        name: elements.authorForm.elements.name.value.trim(),
        nationality: elements.authorForm.elements.nationality.value.trim(),
        birthYear: elements.authorForm.elements.birthYear.value
            ? Number(elements.authorForm.elements.birthYear.value) : null
    };
    const id = elements.authorForm.dataset.authorId;
    try {
        if (id) {
            await api.updateAuthor(id, author);
            showToast("Autor actualizado correctamente.", 200);
        } else {
            await api.createAuthor(author);
            showToast("Autor añadido correctamente.", 201);
        }
        elements.authorDialog.close();
        await refreshAll();
    } catch {
        return;
    }
}

async function saveCategory(event) {
    event.preventDefault();
    const returnToBookDialog = elements.bookDialog.open;
    const selectedAuthorId = elements.bookAuthor.value;
    const selectedCategoryIds = [...elements.bookCategoryOptions.querySelectorAll('input[name="categoryIds"]:checked')]
        .map(input => Number(input.value));
    const category = {
        name: elements.categoryForm.elements.name.value.trim(),
        description: elements.categoryForm.elements.description.value.trim()
    };
    try {
        await api.createCategory(category);
        elements.categoryDialog.close();
        showToast(elements.categoryForm.dataset.categoryType === "genre"
            ? "Género añadido correctamente." : "Categoría añadida correctamente.", 201);
        await refreshAll();
        if (returnToBookDialog) {
            const addedCategory = state.categories.find(item => item.name === category.name);
            const categoryIds = addedCategory
                ? [...selectedCategoryIds, Number(addedCategory.id)] : selectedCategoryIds;
            fillBookRelations(selectedAuthorId, categoryIds);
        }
    } catch {
        return;
    }
}

async function changeStock(book, delta) {
    try {
        await api.adjustStock(book.id, delta);
        await refreshAll();
    } catch {
        return;
    }
}

async function deleteBook(book) {
    if (!window.confirm(`¿Eliminar “${book.title}” del catálogo?`)) {
        return;
    }
    try {
        await api.deleteBook(book.id);
        showToast("Libro eliminado.", 204);
        await refreshAll();
    } catch {
        return;
    }
}

async function deleteAuthor(author) {
    if (!window.confirm(`¿Eliminar a ${author.name}?`)) {
        return;
    }
    try {
        await api.deleteAuthor(author.id);
        showToast("Autor eliminado.", 204);
        await refreshAll();
    } catch {
        return;
    }
}

async function deleteCategory(category) {
    if (!window.confirm(`¿Eliminar la categoría “${category.name}”? Los libros conservarán sus datos.`)) {
        return;
    }
    try {
        await api.deleteCategory(category.id);
        showToast("Categoría eliminada.", 204);
        await refreshAll();
    } catch {
        return;
    }
}

function bindEvents() {
    for (const tab of elements.tabs) {
        tab.addEventListener("click", () => activateTab(tab.dataset.tab));
        tab.addEventListener("keydown", event => {
            if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") {
                return;
            }
            event.preventDefault();
            const currentIndex = elements.tabs.indexOf(tab);
            const direction = event.key === "ArrowRight" ? 1 : -1;
            const nextTab = elements.tabs[(currentIndex + direction + elements.tabs.length) % elements.tabs.length];
            activateTab(nextTab.dataset.tab, true);
        });
    }
    elements.primaryAction.addEventListener("click", () => {
        const activeTab = elements.tabs.find(tab => tab.getAttribute("aria-selected") === "true")?.dataset.tab;
        if (activeTab === "authors") {
            openNewAuthorDialog();
        } else if (activeTab === "categories") {
            openNewCategoryDialog();
        } else {
            openNewBookDialog();
        }
    });
    elements.addBook.addEventListener("click", openNewBookDialog);
    elements.addAuthor.addEventListener("click", openNewAuthorDialog);
    elements.addCategory.addEventListener("click", () => openNewCategoryDialog());
    document.getElementById("add-category-from-book").addEventListener("click", () => openNewCategoryDialog());
    document.getElementById("add-genre-from-book").addEventListener("click", () => openNewCategoryDialog("genre"));
    elements.search.addEventListener("input", () => {
        window.clearTimeout(searchTimer);
        searchTimer = window.setTimeout(refreshBooks, 250);
    });
    elements.categoryFilter.addEventListener("change", refreshBooks);
    elements.bookForm.addEventListener("submit", saveBook);
    elements.authorForm.addEventListener("submit", saveAuthor);
    elements.categoryForm.addEventListener("submit", saveCategory);

    for (const button of document.querySelectorAll("[data-close-dialog]")) {
        button.addEventListener("click", () => button.closest("dialog")?.close());
    }
    for (const dialog of document.querySelectorAll("dialog")) {
        dialog.addEventListener("click", event => {
            if (event.target === dialog) {
                dialog.close();
            }
        });
    }
    window.addEventListener("app-toast", event => {
        showToast(event.detail?.message || "Ocurrió un error inesperado.", event.detail?.status || 0);
    });
}

function setTodayLabel() {
    elements.today.textContent = new Intl.DateTimeFormat("es-ES", {
        weekday: "long", day: "numeric", month: "long", year: "numeric"
    }).format(new Date());
}

bindEvents();
setTodayLabel();
activateTab("catalog");
refreshAll();