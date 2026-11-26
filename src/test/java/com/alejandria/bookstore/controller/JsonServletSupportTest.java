package com.alejandria.bookstore.controller;

import com.alejandria.bookstore.exception.DataAccessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JsonServletSupportTest {
    @Test
    void internalErrorReturnsGenericMessageWithoutLeakingDetails() throws IOException {
        StringWriter body = new StringWriter();
        HttpServletRequest request = request();
        HttpServletResponse response = response(body);

        new TestServlet().execute(request, response,
                () -> { throw new IllegalStateException("private database connection detail"); });

        verify(response).setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        assertTrue(body.toString().contains("Ocurrió un error interno."));
        assertFalse(body.toString().contains("private database connection detail"));
    }

    @Test
    void referentialIntegrityConflictReturns409WithSafeMessage() throws IOException {
        StringWriter body = new StringWriter();
        HttpServletRequest request = request();
        HttpServletResponse response = response(body);

        new TestServlet().execute(request, response,
                () -> { throw new DataAccessException("private constraint detail", null, "23503"); });

        verify(response).setStatus(HttpServletResponse.SC_CONFLICT);
        assertTrue(body.toString().contains("La operación entra en conflicto con relaciones existentes."));
        assertFalse(body.toString().contains("private constraint detail"));
    }

    private static HttpServletRequest request() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/books");
        return request;
    }

    private static HttpServletResponse response(StringWriter body) throws IOException {
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.isCommitted()).thenReturn(false);
        when(response.getWriter()).thenReturn(new PrintWriter(body));
        return response;
    }

    private static final class TestServlet extends JsonServletSupport {
        private void execute(HttpServletRequest request, HttpServletResponse response, RequestAction action)
                throws IOException {
            handleRequest(request, response, action);
        }
    }
}