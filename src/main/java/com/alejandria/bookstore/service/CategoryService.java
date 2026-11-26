package com.alejandria.bookstore.service;

import com.alejandria.bookstore.dao.CategoryDAO;
import com.alejandria.bookstore.dto.CategoryDTO;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.model.Category;

import java.util.List;

public class CategoryService {
    private final CategoryDAO categoryDAO;

    public CategoryService(CategoryDAO categoryDAO) {
        this.categoryDAO = categoryDAO;
    }

    public List<CategoryDTO> listCategories() {
        return categoryDAO.findAll().stream().map(CategoryService::toDTO).toList();
    }

    public CategoryDTO getCategory(int id) {
        return toDTO(categoryDAO.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la categoría.")));
    }

    public CategoryDTO createCategory(CategoryDTO request) {
        String name = validate(request);
        if (categoryDAO.findByName(name).isPresent()) {
            throw new DuplicateResourceException("Ya existe una categoría con ese nombre.", null);
        }
        Category category = new Category(null, name, request.getDescription() == null
                ? null : request.getDescription().trim());
        return toDTO(categoryDAO.create(category));
    }

    public void deleteCategory(int id) {
        categoryDAO.findById(id).orElseThrow(() -> new ResourceNotFoundException("No se encontró la categoría."));
        categoryDAO.deleteById(id);
    }

    private static String validate(CategoryDTO category) {
        if (category == null || category.getName() == null || category.getName().isBlank()) {
            throw new ValidationException("El nombre de la categoría es obligatorio.");
        }
        String name = category.getName().trim();
        if (name.length() > 80) {
            throw new ValidationException("El nombre de la categoría no puede superar 80 caracteres.");
        }
        if (category.getDescription() != null && category.getDescription().length() > 255) {
            throw new ValidationException("La descripción no puede superar 255 caracteres.");
        }
        return name;
    }

    private static CategoryDTO toDTO(Category category) {
        return new CategoryDTO(category.getId(), category.getName(), category.getDescription());
    }
}