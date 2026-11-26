package com.alejandria.bookstore.service;

import com.alejandria.bookstore.dao.AuthorDAO;
import com.alejandria.bookstore.dto.AuthorDTO;
import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.model.Author;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthorServiceTest {
    @Mock
    private AuthorDAO authorDAO;

    @InjectMocks
    private AuthorService authorService;

    @Test
    void createAuthorTrimsAndReturnsMappedDto() {
        when(authorDAO.create(any(Author.class))).thenAnswer(invocation -> {
            Author author = invocation.getArgument(0, Author.class);
            author.setId(5);
            return author;
        });

        AuthorDTO created = authorService.createAuthor(new AuthorDTO(null, "  Isabel Allende ", "Chilena", 1942, null));

        assertEquals(5, created.getId());
        assertEquals("Isabel Allende", created.getName());
        verify(authorDAO).create(any(Author.class));
    }

    @Test
    void getAuthorReturnsDto() {
        when(authorDAO.findById(5)).thenReturn(Optional.of(author(5)));

        AuthorDTO result = authorService.getAuthor(5);

        assertEquals("Autor de prueba", result.getName());
    }

    @Test
    void updateAuthorPreservesIdentifierAndCreationTime() {
        LocalDateTime createdAt = LocalDateTime.of(2020, 1, 2, 3, 4);
        Author existing = author(5);
        existing.setCreatedAt(createdAt);
        when(authorDAO.findById(5)).thenReturn(Optional.of(existing));
        when(authorDAO.update(any(Author.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, Author.class));

        AuthorDTO updated = authorService.updateAuthor(5, new AuthorDTO(null, "Nuevo nombre", null, null, null));

        ArgumentCaptor<Author> captor = ArgumentCaptor.forClass(Author.class);
        verify(authorDAO).update(captor.capture());
        assertEquals(5, captor.getValue().getId());
        assertEquals(createdAt, captor.getValue().getCreatedAt());
        assertEquals("Nuevo nombre", updated.getName());
    }

    @Test
    void deleteAuthorDeletesWhenNoBooksAreAssociated() {
        when(authorDAO.findById(5)).thenReturn(Optional.of(author(5)));
        when(authorDAO.hasBooks(5)).thenReturn(false);

        authorService.deleteAuthor(5);

        verify(authorDAO).deleteById(5);
    }

    @Test
    void deleteAuthorRejectsAuthorsWithBooks() {
        when(authorDAO.findById(5)).thenReturn(Optional.of(author(5)));
        when(authorDAO.hasBooks(5)).thenReturn(true);

        DataAccessException exception = assertThrows(DataAccessException.class, () -> authorService.deleteAuthor(5));

        assertEquals("23503", exception.getSqlState());
        verify(authorDAO, never()).deleteById(5);
    }

    @Test
    void createAuthorRejectsBlankName() {
        assertThrows(ValidationException.class,
                () -> authorService.createAuthor(new AuthorDTO(null, "  ", null, null, null)));

        verify(authorDAO, never()).create(any(Author.class));
    }

    @Test
    void missingAuthorReturnsNotFound() {
        when(authorDAO.findById(99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> authorService.getAuthor(99));
    }

    private static Author author(int id) {
        return new Author(id, "Autor de prueba", "Española", 1970, LocalDateTime.of(2020, 1, 1, 0, 0));
    }
}