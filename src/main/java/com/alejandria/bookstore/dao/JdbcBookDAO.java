package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.exception.DuplicateResourceException;
import com.alejandria.bookstore.exception.ResourceNotFoundException;
import com.alejandria.bookstore.exception.ValidationException;
import com.alejandria.bookstore.model.Book;
import com.alejandria.bookstore.model.Category;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcBookDAO implements BookDAO {
    private static final String BOOKS_BY_FILTER = """
            SELECT b.id, b.isbn, b.title, b.synopsis, b.price, b.stock, b.published_year,
                   b.author_id, a.name AS author_name, b.created_at,
                   c.id AS category_id, c.name AS category_name, c.description AS category_description
            FROM books b
            JOIN authors a ON a.id = b.author_id
            LEFT JOIN book_categories bc ON bc.book_id = b.id
            LEFT JOIN categories c ON c.id = bc.category_id
            WHERE (? IS NULL OR b.title ILIKE ? OR b.isbn ILIKE ?)
              AND (? IS NULL OR EXISTS (
                  SELECT 1 FROM book_categories filter_bc
                  WHERE filter_bc.book_id = b.id AND filter_bc.category_id = ?
              ))
            ORDER BY b.id, c.id
            """;
    private static final String BOOK_BY_ID = """
            SELECT b.id, b.isbn, b.title, b.synopsis, b.price, b.stock, b.published_year,
                   b.author_id, a.name AS author_name, b.created_at,
                   c.id AS category_id, c.name AS category_name, c.description AS category_description
            FROM books b
            JOIN authors a ON a.id = b.author_id
            LEFT JOIN book_categories bc ON bc.book_id = b.id
            LEFT JOIN categories c ON c.id = bc.category_id
            WHERE b.id = ?
            ORDER BY c.id
            """;
    private static final String BOOK_BY_ISBN = """
            SELECT b.id, b.isbn, b.title, b.synopsis, b.price, b.stock, b.published_year,
                   b.author_id, a.name AS author_name, b.created_at,
                   c.id AS category_id, c.name AS category_name, c.description AS category_description
            FROM books b
            JOIN authors a ON a.id = b.author_id
            LEFT JOIN book_categories bc ON bc.book_id = b.id
            LEFT JOIN categories c ON c.id = bc.category_id
            WHERE b.isbn = ?
            ORDER BY c.id
            """;
    private static final String INSERT_BOOK = """
            INSERT INTO books (isbn, title, synopsis, price, stock, published_year, author_id)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String UPDATE_BOOK = """
            UPDATE books
            SET isbn = ?, title = ?, synopsis = ?, price = ?, stock = ?, published_year = ?, author_id = ?
            WHERE id = ?
            """;
    private static final String DELETE_CATEGORIES = "DELETE FROM book_categories WHERE book_id = ?";
    private static final String INSERT_CATEGORY = "INSERT INTO book_categories (book_id, category_id) VALUES (?, ?)";

    private final DataSource dataSource;

    public JdbcBookDAO(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public List<Book> findAll(String query, Integer categoryId) {
        String pattern = query == null || query.isBlank() ? null : "%" + query.trim() + "%";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(BOOKS_BY_FILTER)) {
            setNullableString(statement, 1, pattern);
            setNullableString(statement, 2, pattern);
            setNullableString(statement, 3, pattern);
            setNullableInteger(statement, 4, categoryId);
            setNullableInteger(statement, 5, categoryId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return mapBooks(resultSet);
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Optional<Book> findById(int id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(BOOK_BY_ID)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Book> books = mapBooks(resultSet);
                return books.stream().findFirst();
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Optional<Book> findByIsbn(String isbn) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(BOOK_BY_ISBN)) {
            statement.setString(1, isbn);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Book> books = mapBooks(resultSet);
                return books.stream().findFirst();
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public Book create(Book book, List<Integer> categoryIds) {
        return saveWithCategories(book, categoryIds, true);
    }

    @Override
    public Book update(Book book, List<Integer> categoryIds) {
        return saveWithCategories(book, categoryIds, false);
    }

    @Override
    public void deleteById(int id) {
        String sql = "DELETE FROM books WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new ResourceNotFoundException("Book not found");
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    @Override
    public void adjustStock(int id, int delta) {
        String sql = "UPDATE books SET stock = stock + ? WHERE id = ? AND stock + ? >= 0";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, delta);
            statement.setInt(2, id);
            statement.setInt(3, delta);
            if (statement.executeUpdate() == 0) {
                if (bookExists(connection, id)) {
                    throw new ValidationException("Stock cannot become negative");
                }
                throw new ResourceNotFoundException("Book not found");
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private Book saveWithCategories(Book book, List<Integer> categoryIds, boolean insert) {
        try (Connection connection = dataSource.getConnection()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            try {
                connection.setAutoCommit(false);
                try {
                    if (insert) {
                        insertBook(connection, book);
                    } else {
                        updateBook(connection, book);
                    }
                    synchronizeCategories(connection, book.getId(), categoryIds);
                    connection.commit();
                    return book;
                } catch (SQLException exception) {
                    rollback(connection, exception);
                    throw translate(exception);
                } catch (RuntimeException exception) {
                    rollback(connection, exception);
                    throw exception;
                } finally {
                    connection.setAutoCommit(previousAutoCommit);
                }
            } catch (SQLException exception) {
                throw translate(exception);
            }
        } catch (SQLException exception) {
            throw translate(exception);
        }
    }

    private static void insertBook(Connection connection, Book book) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_BOOK, Statement.RETURN_GENERATED_KEYS)) {
            bindBook(statement, book);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new DataAccessException("Book identifier was not generated", null, null);
                }
                book.setId(keys.getInt(1));
            }
        }
    }

    private static void updateBook(Connection connection, Book book) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_BOOK)) {
            bindBook(statement, book);
            statement.setInt(8, book.getId());
            if (statement.executeUpdate() == 0) {
                throw new ResourceNotFoundException("Book not found");
            }
        }
    }

    private static void synchronizeCategories(Connection connection, int bookId, List<Integer> categoryIds)
            throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(DELETE_CATEGORIES)) {
            delete.setInt(1, bookId);
            delete.executeUpdate();
        }
        if (categoryIds == null || categoryIds.isEmpty()) {
            return;
        }
        try (PreparedStatement insert = connection.prepareStatement(INSERT_CATEGORY)) {
            for (Integer categoryId : categoryIds) {
                insert.setInt(1, bookId);
                insert.setInt(2, categoryId);
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static void bindBook(PreparedStatement statement, Book book) throws SQLException {
        statement.setString(1, book.getIsbn());
        statement.setString(2, book.getTitle());
        statement.setString(3, book.getSynopsis());
        statement.setBigDecimal(4, book.getPrice());
        statement.setInt(5, book.getStock());
        setNullableInteger(statement, 6, book.getPublishedYear());
        statement.setInt(7, book.getAuthorId());
    }

    private static List<Book> mapBooks(ResultSet resultSet) throws SQLException {
        Map<Integer, Book> booksById = new LinkedHashMap<>();
        while (resultSet.next()) {
            int bookId = resultSet.getInt("id");
            Book book = booksById.get(bookId);
            if (book == null) {
                book = mapBook(resultSet);
                booksById.put(bookId, book);
            }
            int categoryId = resultSet.getInt("category_id");
            if (!resultSet.wasNull()) {
                book.getCategories().add(new Category(categoryId, resultSet.getString("category_name"),
                        resultSet.getString("category_description")));
            }
        }
        return new ArrayList<>(booksById.values());
    }

    private static Book mapBook(ResultSet resultSet) throws SQLException {
        Timestamp createdAt = resultSet.getTimestamp("created_at");
        return new Book(resultSet.getInt("id"), resultSet.getString("isbn"), resultSet.getString("title"),
                resultSet.getString("synopsis"), resultSet.getBigDecimal("price"), resultSet.getInt("stock"),
                (Integer) resultSet.getObject("published_year"), resultSet.getInt("author_id"),
                resultSet.getString("author_name"), createdAt == null ? null : createdAt.toLocalDateTime(),
                new ArrayList<>());
    }

    private static boolean bookExists(Connection connection, int id) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM books WHERE id = ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        }
    }

    private static void setNullableString(PreparedStatement statement, int index, String value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.VARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    private static void setNullableInteger(PreparedStatement statement, int index, Integer value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static void rollback(Connection connection, Exception originalException) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }

    private static RuntimeException translate(SQLException exception) {
        if ("23505".equals(exception.getSQLState())) {
            return new DuplicateResourceException("A resource with the same unique value already exists", exception);
        }
        return new DataAccessException("Could not access book data", exception, exception.getSQLState());
    }
}