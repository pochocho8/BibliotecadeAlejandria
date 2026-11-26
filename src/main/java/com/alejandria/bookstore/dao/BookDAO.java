package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.model.Book;

import java.util.List;
import java.util.Optional;

public interface BookDAO {
    List<Book> findAll(String query, Integer categoryId);

    Optional<Book> findById(int id);

    Optional<Book> findByIsbn(String isbn);

    Book create(Book book, List<Integer> categoryIds);

    Book update(Book book, List<Integer> categoryIds);

    void deleteById(int id);

    void adjustStock(int id, int delta);
}