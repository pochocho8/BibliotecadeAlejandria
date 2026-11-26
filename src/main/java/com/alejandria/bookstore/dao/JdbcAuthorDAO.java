package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.model.Author;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcAuthorDAO implements AuthorDAO {
    private static final String SELECT_ALL = """
            SELECT id, name, nationality, birth_year, created_at
            FROM authors
            ORDER BY name, id
            """;
    private static final String SELECT_BY_ID = """
            SELECT id, name, nationality, birth_year, created_at
            FROM authors
            WHERE id = ?
            """;
    private static final String SELECT_BY_NAME = """
            SELECT id, name, nationality, birth_year, created_at
            FROM authors
            WHERE name = ?
            """;
    private final DataSource dataSource;

    public JdbcAuthorDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Author> findAll() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
             ResultSet resultSet = statement.executeQuery()) {
            List<Author> authors = new ArrayList<>();
            while (resultSet.next()) {
                authors.add(mapAuthor(resultSet));
            }
            return authors;
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Optional<Author> findById(int id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapAuthor(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Optional<Author> findByName(String name) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_NAME)) {
            statement.setString(1, name);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(mapAuthor(resultSet)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Author create(Author author) {
        String sql = "INSERT INTO authors (name, nationality, birth_year) VALUES (?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindAuthor(statement, author);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("Author identifier was not generated", null, null);
                }
                author.setId(keys.getInt(1));
                return author;
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Author update(Author author) {
        String sql = "UPDATE authors SET name = ?, nationality = ?, birth_year = ? WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindAuthor(statement, author);
            statement.setInt(4, author.getId());
            if (statement.executeUpdate() == 0) {
                throw new ResourceNotFoundException("Author not found");
            }
            return author;
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public boolean hasBooks(int authorId) {
        String sql = "SELECT EXISTS (SELECT 1 FROM books WHERE author_id = ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, authorId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public void deleteById(int id) {
        String sql = "DELETE FROM authors WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new ResourceNotFoundException("Author not found");
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private static void bindAuthor(PreparedStatement statement, Author author) throws SQLException {
        statement.setString(1, author.getName());
        statement.setString(2, author.getNationality());
        if (author.getBirthYear() == null) {
            statement.setNull(3, Types.INTEGER);
        } else {
            statement.setInt(3, author.getBirthYear());
        }
    }

    private static Author mapAuthor(ResultSet resultSet) throws SQLException {
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new Author(resultSet.getInt("id"), resultSet.getString("name"),
                resultSet.getString("nationality"), (Integer) resultSet.getObject("birth_year"),
                createdAt == null ? null : createdAt.toLocalDateTime());
    }

    private static RuntimeException translate(SQLException exception) {
        if ("23505".equals(exception.getSQLState())) {
            return new DuplicateResourceException("A resource with the same unique value already exists", exception);
        }
        return new DataAccessException("Could not access author data", exception, exception.getSQLState());
    }
}