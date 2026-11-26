package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.model.Category;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcCategoryDAO implements CategoryDAO {
    private static final String SELECT_ALL = """
            SELECT id, name, description
            FROM categories
            ORDER BY name, id
            """;
    private static final String SELECT_BY_ID = """
            SELECT id, name, description
            FROM categories
            WHERE id = ?
            """;
    private static final String SELECT_BY_NAME = """
            SELECT id, name, description
            FROM categories
            WHERE name = ?
            """;
    private final DataSource dataSource;

    public JdbcCategoryDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Category> findAll() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
             ResultSet resultSet = statement.executeQuery()) {
            List<Category> categories = new ArrayList<>();
            while (resultSet.next()) {
                categories.add(mapCategory(resultSet));
            }
            return categories;
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Optional<Category> findById(int id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapCategory(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Optional<Category> findByName(String name) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_NAME)) {
            statement.setString(1, name);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapCategory(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Category create(Category category) {
        String sql = "INSERT INTO categories (name, description) VALUES (?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, category.getName());
            statement.setString(2, category.getDescription());
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("Category identifier was not generated", null, null);
                }
                category.setId(keys.getInt(1));
                return category;
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public void deleteById(int id) {
        String sql = "DELETE FROM categories WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new ResourceNotFoundException("Category not found");
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private static Category mapCategory(ResultSet resultSet) throws SQLException {
        return new Category(resultSet.getInt("id"), resultSet.getString("name"), resultSet.getString("description"));
    }

    private static RuntimeException translate(SQLException exception) {
        if ("23505".equals(exception.getSQLState())) {
            return new DuplicateResourceException("A resource with the same unique value already exists", exception);
        }
        return new DataAccessException("Could not access category data", exception, exception.getSQLState());
    }
}