package com.alejandria.bookstore.service;

import com.alejandria.bookstore.dao.AuthorDAO;
import com.alejandria.bookstore.dao.BookDAO;
import com.alejandria.bookstore.dao.CategoryDAO;
import com.alejandria.bookstore.dto.BookRequestDTO;
import com.alejandria.bookstore.dto.BookResponseDTO;
import com.alejandria.bookstore.dto.CategoryDTO;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.model.Author;
import com.alejandria.bookstore.model.Book;
import com.alejandria.bookstore.model.Category;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class BookService {
    private final BookDAO bookDAO;
    private final AuthorDAO authorDAO;
    private final CategoryDAO categoryDAO;

    public BookService(BookDAO bookDAO, AuthorDAO authorDAO, CategoryDAO categoryDAO) {
        this.bookDAO = bookDAO;
        this.authorDAO = authorDAO;
        this.categoryDAO = categoryDAO;
    }

    public List<BookResponseDTO> listBooks(String query, Integer categoryId) {
        if (categoryId != null && categoryId <= 0) {
            throw new ValidationException("El identificador de categoría debe ser positivo.");
        }
        return bookDAO.findAll(query, categoryId).stream().map(BookService::toDTO).toList();
    }

    public BookResponseDTO getBook(int id) {
        return toDTO(findBook(id));
    }

    public BookResponseDTO createBook(BookRequestDTO request) {
        ValidatedRequest validated = validate(request, null);
        Book created = bookDAO.create(toEntity(request, validated.isbn(), null, null), validated.categoryIds());
        return toDTO(findBook(created.getId()));
    }

    public BookResponseDTO updateBook(int id, BookRequestDTO request) {
        Book existing = findBook(id);
        ValidatedRequest validated = validate(request, id);
        Book updated = bookDAO.update(toEntity(request, validated.isbn(), id, existing.getCreatedAt()),
                validated.categoryIds());
        return toDTO(findBook(updated.getId()));
    }

    public void deleteBook(int id) {
        findBook(id);
        bookDAO.deleteById(id);
    }

    public BookResponseDTO adjustStock(int id, int delta) {
        if (delta == 0) {
            throw new ValidationException("El ajuste de stock no puede ser cero.");
        }
        findBook(id);
        bookDAO.adjustStock(id, delta);
        return getBook(id);
    }

    private ValidatedRequest validate(BookRequestDTO request, Integer currentBookId) {
        if (request == null) {
            throw new ValidationException("El cuerpo de la solicitud es obligatorio.");
        }
        String isbn = normalizeIsbn(request.getIsbn());
        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new ValidationException("El título del libro es obligatorio.");
        }
        if (request.getTitle().trim().length() > 200) {
            throw new ValidationException("El título no puede superar 200 caracteres.");
        }
        if (request.getPrice() == null || request.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("El precio debe ser mayor o igual que cero.");
        }
        if (request.getStock() == null || request.getStock() < 0) {
            throw new ValidationException("El stock debe ser mayor o igual que cero.");
        }
        if (request.getAuthorId() == null || request.getAuthorId() <= 0
                || authorDAO.findById(request.getAuthorId()).isEmpty()) {
            throw new ResourceNotFoundException("No se encontró el autor indicado.");
        }
        List<Integer> categoryIds = validateCategories(request.getCategoryIds());
        bookDAO.findByIsbn(isbn).ifPresent(existing -> {
            if (currentBookId == null || !currentBookId.equals(existing.getId())) {
                throw new DuplicateResourceException("Ya existe un libro con ese ISBN.", null);
            }
        });
        return new ValidatedRequest(isbn, categoryIds);
    }

    private List<Integer> validateCategories(List<Integer> categoryIds) {
        if (categoryIds == null) {
            return List.of();
        }
        Set<Integer> uniqueIds = new LinkedHashSet<>();
        for (Integer categoryId : categoryIds) {
            if (categoryId == null || categoryId <= 0) {
                throw new ValidationException("Los identificadores de categoría deben ser positivos.");
            }
            if (!uniqueIds.add(categoryId)) {
                throw new ValidationException("No se puede repetir una categoría.");
            }
            if (categoryDAO.findById(categoryId).isEmpty()) {
                throw new ResourceNotFoundException("No se encontró una de las categorías indicadas.");
            }
        }
        return new ArrayList<>(uniqueIds);
    }

    private Book findBook(int id) {
        return bookDAO.findById(id).orElseThrow(() -> new ResourceNotFoundException("No se encontró el libro."));
    }

    private static String normalizeIsbn(String input) {
        if (input == null || input.isBlank()) {
            throw new ValidationException("El ISBN es obligatorio.");
        }
        String isbn = input.trim().replace("-", "");
        if (isbn.length() == 10 && isValidIsbn10(isbn)) {
            String body = "978" + isbn.substring(0, 9);
            return body + isbn13CheckDigit(body);
        }
        if (isbn.length() == 13 && (isbn.startsWith("978") || isbn.startsWith("979")) && isValidIsbn13(isbn)) {
            return isbn;
        }
        throw new ValidationException("El ISBN debe ser ISBN-10 o ISBN-13 válido, con checksum correcto.");
    }

    private static boolean isValidIsbn10(String isbn) {
        int sum = 0;
        for (int index = 0; index < 10; index++) {
            char character = isbn.charAt(index);
            int digit;
            if (index == 9 && (character == 'X' || character == 'x')) {
                digit = 10;
            } else if (character >= '0' && character <= '9') {
                digit = character - '0';
            } else {
                return false;
            }
            sum += digit * (10 - index);
        }
        return sum % 11 == 0;
    }

    private static boolean isValidIsbn13(String isbn) {
        for (int index = 0; index < isbn.length(); index++) {
            if (isbn.charAt(index) < '0' || isbn.charAt(index) > '9') {
                return false;
            }
        }
        int sum = 0;
        for (int index = 0; index < 12; index++) {
            sum += (isbn.charAt(index) - '0') * (index % 2 == 0 ? 1 : 3);
        }
        return (10 - sum % 10) % 10 == isbn.charAt(12) - '0';
    }

    private static char isbn13CheckDigit(String twelveDigits) {
        int sum = 0;
        for (int index = 0; index < twelveDigits.length(); index++) {
            sum += (twelveDigits.charAt(index) - '0') * (index % 2 == 0 ? 1 : 3);
        }
        return (char) ('0' + (10 - sum % 10) % 10);
    }

    private static Book toEntity(BookRequestDTO request, String isbn, Integer id, java.time.LocalDateTime createdAt) {
        return new Book(id, isbn, request.getTitle().trim(), request.getSynopsis(), request.getPrice(),
                request.getStock(), request.getPublishedYear(), request.getAuthorId(), null, createdAt, List.of());
    }

    private static BookResponseDTO toDTO(Book book) {
        List<CategoryDTO> categories = book.getCategories().stream()
                .map(BookService::toCategoryDTO)
                .toList();
        return new BookResponseDTO(book.getId(), book.getIsbn(), book.getTitle(), book.getSynopsis(), book.getPrice(),
                book.getStock(), book.getPublishedYear(), book.getAuthorId(), book.getAuthorName(), categories,
                book.getCreatedAt());
    }

    private static CategoryDTO toCategoryDTO(Category category) {
        return new CategoryDTO(category.getId(), category.getName(), category.getDescription());
    }

    private record ValidatedRequest(String isbn, List<Integer> categoryIds) {
    }
}