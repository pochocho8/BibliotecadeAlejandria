class ApiError extends Error {
    constructor(message, status = 0) {
        super(message);
        this.name = "ApiError";
        this.status = status;
    }
}

function notifyError(error) {
    window.dispatchEvent(new CustomEvent("app-toast", {
        detail: { message: error.message, status: error.status }
    }));
}

async function request(path, options = {}) {
    const requestOptions = { ...options, headers: { ...options.headers } };
    if (options.body !== undefined) {
        requestOptions.headers["Content-Type"] = "application/json; charset=UTF-8";
        requestOptions.body = JSON.stringify(options.body);
    }

    try {
        const response = await fetch(path, requestOptions);
        if (response.status === 204) {
            return null;
        }

        let payload = null;
        try {
            payload = await response.json();
        } catch {
            payload = null;
        }

        if (!response.ok) {
            const error = new ApiError(payload?.message || "No se pudo completar la solicitud.", response.status);
            notifyError(error);
            throw error;
        }
        return payload;
    } catch (error) {
        if (error instanceof ApiError) {
            throw error;
        }
        const apiError = new ApiError("No se pudo conectar con la biblioteca. Comprueba tu conexión e inténtalo de nuevo.");
        notifyError(apiError);
        throw apiError;
    }
}

function collectionQuery(query, categoryId) {
    const parameters = new URLSearchParams();
    if (query) {
        parameters.set("q", query);
    }
    if (categoryId) {
        parameters.set("categoryId", categoryId);
    }
    const suffix = parameters.toString();
    return suffix ? `?${suffix}` : "";
}

export const api = {
    getBooks: (query = "", categoryId = "") =>
        request(`/api/books${collectionQuery(query, categoryId)}`),
    createBook: book => request("/api/books", { method: "POST", body: book }),
    updateBook: (id, book) => request(`/api/books/${id}`, { method: "PUT", body: book }),
    deleteBook: id => request(`/api/books/${id}`, { method: "DELETE" }),
    adjustStock: (id, delta) => request(`/api/books/${id}/stock`, { method: "PATCH", body: { delta } }),
    getAuthors: () => request("/api/authors"),
    createAuthor: author => request("/api/authors", { method: "POST", body: author }),
    updateAuthor: (id, author) => request(`/api/authors/${id}`, { method: "PUT", body: author }),
    deleteAuthor: id => request(`/api/authors/${id}`, { method: "DELETE" }),
    getCategories: () => request("/api/categories"),
    createCategory: category => request("/api/categories", { method: "POST", body: category }),
    deleteCategory: id => request(`/api/categories/${id}`, { method: "DELETE" })
};