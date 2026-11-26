package com.alejandria.bookstore.dao;

import com.alejandria.bookstore.exception.DataAccessException;
import com.alejandria.bookstore.model.Book;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JdbcBookDAOTest {
    @Mock
    private DataSource dataSource;

    @Mock
    private Connection connection;

    @Mock
    private PreparedStatement bookInsertStatement;

    @Mock
    private PreparedStatement deleteCategoriesStatement;

    @Mock
    private PreparedStatement insertCategoryStatement;

    @Mock
    private ResultSet generatedKeys;

    private JdbcBookDAO bookDAO;

    @BeforeEach
    void setUp() throws SQLException {
        bookDAO = new JdbcBookDAO(dataSource);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getAutoCommit()).thenReturn(true);
        when(connection.prepareStatement(anyString(), eq(Statement.RETURN_GENERATED_KEYS)))
                .thenReturn(bookInsertStatement);
        when(connection.prepareStatement(anyString())).thenReturn(deleteCategoriesStatement, insertCategoryStatement);
        when(bookInsertStatement.getGeneratedKeys()).thenReturn(generatedKeys);
        when(generatedKeys.next()).thenReturn(true);
        when(generatedKeys.getInt(1)).thenReturn(42);
        when(bookInsertStatement.executeUpdate()).thenReturn(1);
        when(deleteCategoriesStatement.executeUpdate()).thenReturn(0);
    }

    @Test
    void createCommitsTransactionAndRestoresAutoCommit() throws SQLException {
        when(insertCategoryStatement.executeBatch()).thenReturn(new int[]{1});

        Book created = bookDAO.create(book(), List.of(3));

        verify(connection).commit();
        verify(connection, never()).rollback();
        verify(connection).setAutoCommit(false);
        verify(connection).setAutoCommit(true);
        org.junit.jupiter.api.Assertions.assertEquals(42, created.getId());
    }

    @Test
    void createRollsBackWhenCategoryAssociationFailsAndRestoresAutoCommit() throws SQLException {
        when(insertCategoryStatement.executeBatch()).thenThrow(new SQLException("foreign key violation", "23503"));

        assertThrows(DataAccessException.class, () -> bookDAO.create(book(), List.of(999)));

        verify(connection).rollback();
        verify(connection, never()).commit();
        verify(connection).setAutoCommit(false);
        verify(connection).setAutoCommit(true);
    }

    private static Book book() {
        Book book = new Book();
        book.setIsbn("9780306406157");
        book.setTitle("Sample title");
        book.setPrice(new BigDecimal("12.50"));
        book.setStock(2);
        book.setAuthorId(1);
        return book;
    }
}