package com.alejandria.bookstore.service;

import com.alejandria.bookstore.dao.AuthorDAO;
import com.alejandria.bookstore.dao.BookDAO;
import com.alejandria.bookstore.dao.CategoryDAO;
import com.alejandria.bookstore.dto.BookRequestDTO;
import com.alejandria.bookstore.dto.BookResponseDTO;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.model.Author;
import com.alejandria.bookstore.model.Book;
import com.alejandria.bookstore.model.Category;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {
    @Mock
    private BookDAO bookDAO;

    @Mock
    private AuthorDAO authorDAO;

    @Mock
    private CategoryDAO categoryDAO;

    @InjectMocks
    private BookService bookService;

    @Test
    void createBookCanonicalizesIsbn10AndReturnsBookResponse() {
        when(authorDAO.findById(7)).thenReturn(Optional.of(author()));
        when(categoryDAO.findById(2)).thenReturn(Optional.of(category()));
        when(bookDAO.findByIsbn("9780306406157")).thenReturn(Optional.empty());
        when(bookDAO.create(any(Book.class), eq(List.of(2)))).thenReturn(book(44));
        when(bookDAO.findById(44)).thenReturn(Optional.of(book(44)));

        BookRequestDTO request = request();
        request.setIsbn("0-306-40615-2");
        BookResponseDTO response = bookService.createBook(request);

        assertEquals("9780306406157", response.getIsbn());
        assertEquals("Título de prueba", response.getTitle());
        assertEquals("Autora de prueba", response.getAuthorName());
        assertEquals(1, response.getCategories().size());
        ArgumentCaptor<Book> captor = ArgumentCaptor.forClass(Book.class);
        verify(bookDAO).create(captor.capture(), eq(List.of(2)));
        assertEquals("9780306406157", captor.getValue().getIsbn());
    }

    @Test
    void createBookRejectsDuplicateIsbn() {
        when(authorDAO.findById(7)).thenReturn(Optional.of(author()));
        when(categoryDAO.findById(2)).thenReturn(Optional.of(category()));
        when(bookDAO.findByIsbn("9780306406157")).thenReturn(Optional.of(book(3)));

        assertThrows(DuplicateResourceException.class, () -> bookService.createBook(request()));

        verify(bookDAO, never()).create(any(Book.class), anyList());
    }

    @Test
    void createBookRejectsInvalidIsbnChecksum() {
        BookRequestDTO request = request();
        request.setIsbn("9780306406158");

        assertThrows(ValidationException.class, () -> bookService.createBook(request));

        verify(authorDAO, never()).findById(7);
    }

    @Test
    void createBookRejectsNegativePrice() {
        BookRequestDTO request = request();
        request.setPrice(new BigDecimal("-0.01"));

        assertThrows(ValidationException.class, () -> bookService.createBook(request));
    }

    @Test
    void createBookRejectsNegativeStock() {
        BookRequestDTO request = request();
        request.setStock(-1);

        assertThrows(ValidationException.class, () -> bookService.createBook(request));
    }

    @Test
    void createBookRejectsMissingAuthor() {
        when(authorDAO.findById(7)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookService.createBook(request()));
    }

    @Test
    void createBookRejectsMissingCategory() {
        when(authorDAO.findById(7)).thenReturn(Optional.of(author()));
        when(categoryDAO.findById(2)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookService.createBook(request()));
    }

    @Test
    void updateBookKeepsExistingIsbnWithoutTreatingItAsDuplicate() {
        Book existing = book(12);
        Book updated = book(12);
        when(bookDAO.findById(12)).thenReturn(Optional.of(existing)).thenReturn(Optional.of(updated));
        when(authorDAO.findById(7)).thenReturn(Optional.of(author()));
        when(categoryDAO.findById(2)).thenReturn(Optional.of(category()));
        when(bookDAO.findByIsbn("9780306406157")).thenReturn(Optional.of(existing));
        when(bookDAO.update(any(Book.class), eq(List.of(2)))).thenReturn(updated);

        BookResponseDTO response = bookService.updateBook(12, request());

        assertEquals(12, response.getId());
        verify(bookDAO).update(any(Book.class), eq(List.of(2)));
    }

    @Test
    void deleteBookChecksExistenceThenDeletes() {
        when(bookDAO.findById(12)).thenReturn(Optional.of(book(12)));

        bookService.deleteBook(12);

        verify(bookDAO).deleteById(12);
    }

    private static BookRequestDTO request() {
        BookRequestDTO request = new BookRequestDTO();
        request.setIsbn("9780306406157");
        request.setTitle("Título de prueba");
        request.setPrice(new BigDecimal("12.50"));
        request.setStock(3);
        request.setAuthorId(7);
        request.setCategoryIds(List.of(2));
        return request;
    }

    private static Author author() {
        return new Author(7, "Autora de prueba", "Española", 1970, null);
    }

    private static Category category() {
        return new Category(2, "Clásicos", "Literatura clásica");
    }

    private static Book book(int id) {
        Book book = new Book();
        book.setId(id);
        book.setIsbn("9780306406157");
        book.setTitle("Título de prueba");
        book.setPrice(new BigDecimal("12.50"));
        book.setStock(3);
        book.setAuthorId(7);
        book.setAuthorName("Autora de prueba");
        book.setCategories(List.of(category()));
        return book;
    }
}