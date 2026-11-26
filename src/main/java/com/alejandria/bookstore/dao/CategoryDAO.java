package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.model.Category;

import java.util.List;
import java.util.Optional;

public interface CategoryDAO {
    List<Category> findAll();

    Optional<Category> findById(int id);

    Optional<Category> findByName(String name);

    Category create(Category category);

    void deleteById(int id);
}