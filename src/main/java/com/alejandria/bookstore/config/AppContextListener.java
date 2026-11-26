package com.alejandria.bookstore.config;

import com.alejandria.bookstore.dao.AuthorDAO;
import com.alejandria.bookstore.dao.BookDAO;
import com.alejandria.bookstore.dao.CategoryDAO;
import com.alejandria.bookstore.dao.JdbcAuthorDAO;
import com.alejandria.bookstore.dao.JdbcBookDAO;
import com.alejandria.bookstore.dao.JdbcCategoryDAO;
import com.alejandria.bookstore.service.AuthorService;
import com.alejandria.bookstore.service.BookService;
import com.alejandria.bookstore.service.CategoryService;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;

@WebListener
public class AppContextListener implements ServletContextListener {
    public static final String AUTHOR_DAO_ATTRIBUTE = "authorDAO";
    public static final String BOOK_DAO_ATTRIBUTE = "bookDAO";
    public static final String CATEGORY_DAO_ATTRIBUTE = "categoryDAO";
    public static final String AUTHOR_SERVICE_ATTRIBUTE = "authorService";
    public static final String BOOK_SERVICE_ATTRIBUTE = "bookService";
    public static final String CATEGORY_SERVICE_ATTRIBUTE = "categoryService";

    private static final Logger LOGGER = LoggerFactory.getLogger(AppContextListener.class);

    @Override
    public void contextInitialized(ServletContextEvent event) {
        HikariDataSource dataSource = DatabaseConfig.getDataSource();
        try {
            AuthorDAO authorDAO = new JdbcAuthorDAO(dataSource);
            BookDAO bookDAO = new JdbcBookDAO(dataSource);
            CategoryDAO categoryDAO = new JdbcCategoryDAO(dataSource);
            AuthorService authorService = new AuthorService(authorDAO);
            BookService bookService = new BookService(bookDAO, authorDAO, categoryDAO);
            CategoryService categoryService = new CategoryService(categoryDAO);
            event.getServletContext().setAttribute(AUTHOR_DAO_ATTRIBUTE, authorDAO);
            event.getServletContext().setAttribute(BOOK_DAO_ATTRIBUTE, bookDAO);
            event.getServletContext().setAttribute(CATEGORY_DAO_ATTRIBUTE, categoryDAO);
            event.getServletContext().setAttribute(AUTHOR_SERVICE_ATTRIBUTE, authorService);
            event.getServletContext().setAttribute(BOOK_SERVICE_ATTRIBUTE, bookService);
            event.getServletContext().setAttribute(CATEGORY_SERVICE_ATTRIBUTE, categoryService);
        } catch (RuntimeException exception) {
            DatabaseConfig.close();
            throw exception;
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        DatabaseConfig.close();
        deregisterDrivers();
    }

    private void deregisterDrivers() {
        ClassLoader applicationClassLoader = Thread.currentThread().getContextClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == applicationClassLoader) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException exception) {
                    LOGGER.warn("Could not deregister a JDBC driver during shutdown", exception);
                }
            }
        }
    }
}