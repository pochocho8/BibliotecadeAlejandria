package com.alejandria.bookstore.controller;

import com.alejandria.bookstore.config.AppContextListener;
import com.alejandria.bookstore.dto.AuthorDTO;
import com.alejandria.bookstore.service.AuthorService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(urlPatterns = "/api/authors/*")
public class AuthorServlet extends JsonServletSupport {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            String pathInfo = request.getPathInfo();
            AuthorService service = service(request);
            if (isCollectionPath(pathInfo)) {
                writeJson(response, HttpServletResponse.SC_OK, service.listAuthors());
            } else {
                writeJson(response, HttpServletResponse.SC_OK, service.getAuthor(parseId(pathInfo)));
            }
        });
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            requireCollectionPath(request.getPathInfo());
            AuthorDTO created = service(request).createAuthor(readJson(request, AuthorDTO.class));
            writeCreated(request, response, created.getId(), created);
        });
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            int id = parseId(request.getPathInfo());
            AuthorDTO updated = service(request).updateAuthor(id, readJson(request, AuthorDTO.class));
            writeJson(response, HttpServletResponse.SC_OK, updated);
        });
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        handleRequest(request, response, () -> {
            service(request).deleteAuthor(parseId(request.getPathInfo()));
            writeNoContent(response);
        });
    }

    private static AuthorService service(HttpServletRequest request) {
        Object service = request.getServletContext().getAttribute(AppContextListener.AUTHOR_SERVICE_ATTRIBUTE);
        if (service instanceof AuthorService authorService) {
            return authorService;
        }
        throw new IllegalStateException("Author service is not configured");
    }
}