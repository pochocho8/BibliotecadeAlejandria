package com.alejandria.bookstore.controller;

import com.alejandria.bookstore.config.AppContextListener;
import com.alejandria.bookstore.dto.CategoryDTO;
import com.alejandria.bookstore.service.CategoryService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(urlPatterns = "/api/categories/*")
public class CategoryServlet extends JsonServletSupport {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            String pathInfo = request.getPathInfo();
            CategoryService service = service(request);
            if (isCollectionPath(pathInfo)) {
                writeJson(response, HttpServletResponse.SC_OK, service.listCategories());
            } else {
                writeJson(response, HttpServletResponse.SC_OK, service.getCategory(parseId(pathInfo)));
            }
        });
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            requireCollectionPath(request.getPathInfo());
            CategoryDTO created = service(request).createCategory(readJson(request, CategoryDTO.class));
            writeCreated(request, response, created.getId(), created);
        });
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            service(request).deleteCategory(parseId(request.getPathInfo()));
            writeNoContent(response);
        });
    }

    private static CategoryService service(HttpServletRequest request) {
        Object service = request.getServletContext().getAttribute(AppContextListener.CATEGORY_SERVICE_ATTRIBUTE);
        if (service instanceof CategoryService categoryService) {
            return categoryService;
        }
        throw new IllegalStateException("Category service is not configured");
    }
}