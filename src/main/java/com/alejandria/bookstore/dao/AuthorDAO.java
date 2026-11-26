package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.model.Author;

import java.util.List;
import java.util.Optional;

public interface AuthorDAO {
    List<Author> findAll();

    Optional<Author> findById(int id);

    Optional<Author> findByName(String name);

    Author create(Author author);

    Author update(Author author);

    boolean hasBooks(int authorId);

    void deleteById(int id);
}