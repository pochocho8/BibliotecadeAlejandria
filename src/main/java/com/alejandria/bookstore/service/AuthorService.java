package com.alejandria.bookstore.service;

import com.alejandria.bookstore.dao.AuthorDAO;
import com.alejandria.bookstore.dto.AuthorDTO;
import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.model.Author;

import java.util.List;

public class AuthorService {
    private final AuthorDAO authorDAO;

    public AuthorService(AuthorDAO authorDAO) {
        this.authorDAO = authorDAO;
    }

    public List<AuthorDTO> listAuthors() {
        return authorDAO.findAll().stream().map(AuthorService::toDTO).toList();
    }

    public AuthorDTO getAuthor(int id) {
        return toDTO(authorDAO.findById(id).orElseThrow(() -> new ResourceNotFoundException("No se encontró el autor.")));
    }

    public AuthorDTO createAuthor(AuthorDTO request) {
        validate(request);
        return toDTO(authorDAO.create(toEntity(request)));
    }

    public AuthorDTO updateAuthor(int id, AuthorDTO request) {
        Author existing = authorDAO.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el autor."));
        validate(request);
        Author author = toEntity(request);
        author.setId(id);
        author.setCreatedAt(existing.getCreatedAt());
        return toDTO(authorDAO.update(author));
    }

    public void deleteAuthor(int id) {
        authorDAO.findById(id).orElseThrow(() -> new ResourceNotFoundException("No se encontró el autor."));
        if (authorDAO.hasBooks(id)) {
            throw new DataAccessException("No se puede eliminar un autor asociado a libros.", null, "23503");
        }
        authorDAO.deleteById(id);
    }

    private static void validate(AuthorDTO author) {
        if (author == null || author.getName() == null || author.getName().isBlank()) {
            throw new ValidationException("El nombre del autor es obligatorio.");
        }
        if (author.getName().trim().length() > 150) {
            throw new ValidationException("El nombre del autor no puede superar 150 caracteres.");
        }
        if (author.getNationality() != null && author.getNationality().length() > 80) {
            throw new ValidationException("La nacionalidad no puede superar 80 caracteres.");
        }
        if (author.getBirthYear() != null && (author.getBirthYear() <= 0 || author.getBirthYear() > 2026)) {
            throw new ValidationException("El año de nacimiento debe estar entre 1 y 2026.");
        }
    }

    private static Author toEntity(AuthorDTO dto) {
        Author author = new Author();
        author.setName(dto.getName().trim());
        author.setNationality(dto.getNationality() == null ? null : dto.getNationality().trim());
        author.setBirthYear(dto.getBirthYear());
        return author;
    }

    private static AuthorDTO toDTO(Author author) {
        return new AuthorDTO(author.getId(), author.getName(), author.getNationality(), author.getBirthYear(),
                author.getCreatedAt());
    }
}