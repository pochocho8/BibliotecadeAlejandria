package com.alejandria.bookstore.controller;

import com.alejandria.bookstore.config.AppContextListener;
import com.alejandria.bookstore.dto.BookRequestDTO;
import com.alejandria.bookstore.dto.BookResponseDTO;
import com.alejandria.bookstore.dto.StockAdjustmentDTO;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.service.BookService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(urlPatterns = "/api/books/*")
public class BookServlet extends JsonServletSupport {
    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if ("PATCH".equalsIgnoreCase(request.getMethod())) {
            doPatch(request, response);
        } else {
            super.service(request, response);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            String pathInfo = request.getPathInfo();
            BookService service = service(request);
            if (isCollectionPath(pathInfo)) {
                Integer categoryId = parseOptionalInteger(request.getParameter("categoryId"), "categoryId");
                writeJson(response, HttpServletResponse.SC_OK,
                        service.listBooks(request.getParameter("q"), categoryId));
            } else {
                writeJson(response, HttpServletResponse.SC_OK, service.getBook(parseId(pathInfo)));
            }
        });
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            requireCollectionPath(request.getPathInfo());
            BookResponseDTO created = service(request).createBook(readJson(request, BookRequestDTO.class));
            writeCreated(request, response, created.getId(), created);
        });
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            int id = parseId(request.getPathInfo());
            BookResponseDTO updated = service(request).updateBook(id, readJson(request, BookRequestDTO.class));
            writeJson(response, HttpServletResponse.SC_OK, updated);
        });
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            service(request).deleteBook(parseId(request.getPathInfo()));
            writeNoContent(response);
        });
    }

    protected void doPatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            int id = parseStockPath(request.getPathInfo());
            StockAdjustmentDTO adjustment = readJson(request, StockAdjustmentDTO.class);
            if (adjustment == null || adjustment.getDelta() == null) {
                throw new ValidationException("El campo delta es obligatorio.");
            }
            writeJson(response, HttpServletResponse.SC_OK, service(request).adjustStock(id, adjustment.getDelta()));
        });
    }

    private static BookService service(HttpServletRequest request) {
        Object service = request.getServletContext().getAttribute(AppContextListener.BOOK_SERVICE_ATTRIBUTE);
        if (service instanceof BookService bookService) {
            return bookService;
        }
        throw new IllegalStateException("Book service is not configured");
    }

    private static int parseStockPath(String pathInfo) {
        if (pathInfo == null || !pathInfo.matches("/[0-9]+/stock")) {
            throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
        }
        try {
            int id = Integer.parseInt(pathInfo.substring(1, pathInfo.length() - "/stock".length()));
            if (id <= 0) {
                throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new ValidationException("El identificador no es válido.");
        }
    }
}