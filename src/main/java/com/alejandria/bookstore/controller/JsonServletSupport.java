package com.alejandria.bookstore.controller;

import com.alejandria.bookstore.dto.ErrorResponseDTO;
import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

public abstract class JsonServletSupport extends HttpServlet {
    private static final Logger LOGGER = LoggerFactory.getLogger(JsonServletSupport.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    protected final void handleRequest(HttpServletRequest request, HttpServletResponse response,
                                       RequestAction action) throws IOException {
        try {
            request.setCharacterEncoding(StandardCharsets.UTF_8.name());
            action.execute();
        } catch (Exception exception) {
            writeException(request, response, exception);
        }
    }

    protected final <T> T readJson(HttpServletRequest request, Class<T> type) {
        try {
            return OBJECT_MAPPER.readValue(request.getInputStream(), type);
        } catch (IOException exception) {
            LOGGER.warn("Could not deserialize JSON request body as {}", type.getSimpleName(), exception);
            throw new ValidationException("El cuerpo JSON no es válido.");
        }
    }

    protected final void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json; charset=UTF-8");
        OBJECT_MAPPER.writeValue(response.getWriter(), body);
    }

    protected final void writeCreated(HttpServletRequest request, HttpServletResponse response, int id, Object body)
            throws IOException {
        response.setHeader("Location", request.getContextPath() + request.getServletPath() + "/" + id);
        writeJson(response, HttpServletResponse.SC_CREATED, body);
    }

    protected final void writeNoContent(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    protected final boolean isCollectionPath(String pathInfo) {
        return pathInfo == null || pathInfo.isEmpty() || "/".equals(pathInfo);
    }

    protected final int parseId(String pathInfo) {
        if (pathInfo == null || !pathInfo.matches("/[0-9]+")) {
            throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
        }
        try {
            int id = Integer.parseInt(pathInfo.substring(1));
            if (id <= 0) {
                throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
            }
            return id;
        } catch (NumberFormatException exception) {
            throw new ValidationException("El identificador no es válido.");
        }
    }

    protected final Integer parseOptionalInteger(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException exception) {
            throw new ValidationException("El parámetro " + fieldName + " debe ser un número entero.");
        }
    }

    protected final void requireCollectionPath(String pathInfo) {
        if (!isCollectionPath(pathInfo)) {
            throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
        }
    }

    private void writeException(HttpServletRequest request, HttpServletResponse response, Exception exception)
            throws IOException {
        int status = statusFor(exception);
        if (status >= HttpServletResponse.SC_INTERNAL_SERVER_ERROR) {
            LOGGER.error("Request failed for {}", request.getRequestURI(), exception);
        } else {
            LOGGER.warn("Request rejected for {}: {}", request.getRequestURI(), exception.getMessage());
        }
        if (response.isCommitted()) {
            return;
        }
        response.resetBuffer();
        String message = messageFor(exception, status);
        writeJson(response, status, new ErrorResponseDTO(LocalDateTime.now(), status, reasonPhrase(status), message,
                request.getRequestURI()));
    }

    private static int statusFor(Exception exception) {
        if (exception instanceof ValidationException) {
            return HttpServletResponse.SC_BAD_REQUEST;
        }
        if (exception instanceof ResourceNotFoundException) {
            return HttpServletResponse.SC_NOT_FOUND;
        }
        if (exception instanceof DuplicateResourceException) {
            return HttpServletResponse.SC_CONFLICT;
        }
        if (exception instanceof DataAccessException dataAccessException
                && "23503".equals(dataAccessException.getSqlState())) {
            return HttpServletResponse.SC_CONFLICT;
        }
        return HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
    }

    private static String messageFor(Exception exception, int status) {
        if (status == HttpServletResponse.SC_INTERNAL_SERVER_ERROR) {
            return "Ocurrió un error interno. Inténtalo de nuevo más tarde.";
        }
        if (exception instanceof DataAccessException) {
            return "La operación entra en conflicto con relaciones existentes.";
        }
        return exception.getMessage();
    }

    private static String reasonPhrase(int status) {
        return switch (status) {
            case HttpServletResponse.SC_BAD_REQUEST -> "Bad Request";
            case HttpServletResponse.SC_NOT_FOUND -> "Not Found";
            case HttpServletResponse.SC_CONFLICT -> "Conflict";
            default -> "Internal Server Error";
        };
    }

    @FunctionalInterface
    protected interface RequestAction {
        void execute() throws ServletException, IOException;
    }
}