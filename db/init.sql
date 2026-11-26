CREATE TABLE authors (
    id SERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    nationality VARCHAR(80),
    birth_year INT CHECK (birth_year > 0 AND birth_year <= 2026),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE books (
    id SERIAL PRIMARY KEY,
    isbn VARCHAR(20) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    synopsis TEXT,
    price NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    stock INT NOT NULL DEFAULT 0 CHECK (stock >= 0),
    published_year INT,
    author_id INT NOT NULL REFERENCES authors(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE categories (
    id SERIAL PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(255)
);

CREATE TABLE book_categories (
    book_id INT NOT NULL REFERENCES books(id) ON DELETE CASCADE ON UPDATE CASCADE,
    category_id INT NOT NULL REFERENCES categories(id) ON DELETE CASCADE ON UPDATE CASCADE,
    PRIMARY KEY (book_id, category_id)
);

CREATE INDEX idx_books_author_id ON books(author_id);
CREATE INDEX idx_books_title ON books(title);
CREATE INDEX idx_book_categories_category_id ON book_categories(category_id);

INSERT INTO authors (name, nationality, birth_year) VALUES
    ('Miguel de Cervantes', 'Española', 1547),
    ('Roald Dahl', 'Británica', 1916),
    ('George Orwell', 'Británica', 1903),
    ('Jane Austen', 'Británica', 1775),
    ('Harper Lee', 'Estadounidense', 1926),
    ('Paulo Coelho', 'Brasileña', 1947),
    ('Aldous Huxley', 'Británica', 1894),
    ('F. Scott Fitzgerald', 'Estadounidense', 1896),
    ('Cormac McCarthy', 'Estadounidense', 1933);

INSERT INTO categories (name, description) VALUES
    ('Novela Histórica', 'Narrativa ambientada en periodos históricos.'),
    ('Ciencia Ficción', 'Relatos de ciencia, tecnología y futuros posibles.'),
    ('Fantasía', 'Mundos imaginarios y elementos sobrenaturales.'),
    ('Ensayo', 'Obras de análisis, reflexión y divulgación.'),
    ('Thriller', 'Narrativa de suspense y tensión.'),
    ('Clásicos', 'Obras literarias de referencia.');

INSERT INTO books (isbn, title, synopsis, price, stock, published_year, author_id) VALUES
    ('9780306406157', 'El ingenioso hidalgo Don Quijote de la Mancha', 'Aventuras de un hidalgo que decide convertirse en caballero andante.', 19.90, 8, 1605, (SELECT id FROM authors WHERE name = 'Miguel de Cervantes')),
    ('9780140328721', 'Matilda', 'Una niña lectora descubre que posee habilidades extraordinarias.', 14.50, 3, 1988, (SELECT id FROM authors WHERE name = 'Roald Dahl')),
    ('9780451524935', '1984', 'Una sociedad totalitaria vigila cada aspecto de la vida de sus ciudadanos.', 16.25, 12, 1949, (SELECT id FROM authors WHERE name = 'George Orwell')),
    ('9780141439518', 'Orgullo y prejuicio', 'Elizabeth Bennet y Fitzwilliam Darcy superan sus primeras impresiones.', 12.75, 4, 1813, (SELECT id FROM authors WHERE name = 'Jane Austen')),
    ('9780451526342', 'Rebelión en la granja', 'Una fábula política sobre el poder y la revolución.', 15.00, 9, 1945, (SELECT id FROM authors WHERE name = 'George Orwell')),
    ('9780061120084', 'Matar a un ruiseñor', 'Una historia de justicia y empatía en el sur de Estados Unidos.', 17.30, 2, 1960, (SELECT id FROM authors WHERE name = 'Harper Lee')),
    ('9780062315007', 'El alquimista', 'Un pastor andaluz emprende un viaje en busca de un tesoro.', 18.00, 7, 1988, (SELECT id FROM authors WHERE name = 'Paulo Coelho')),
    ('9780060850524', 'Un mundo feliz', 'Una sociedad futurista organizada alrededor de la estabilidad y el consumo.', 13.95, 15, 1932, (SELECT id FROM authors WHERE name = 'Aldous Huxley')),
    ('9780743273565', 'El gran Gatsby', 'La riqueza y los sueños de Jay Gatsby en la década de 1920.', 11.80, 5, 1925, (SELECT id FROM authors WHERE name = 'F. Scott Fitzgerald')),
    ('9780307474278', 'La carretera', 'Un padre y su hijo atraviesan un paisaje devastado.', 16.90, 1, 2006, (SELECT id FROM authors WHERE name = 'Cormac McCarthy'));

INSERT INTO book_categories (book_id, category_id)
SELECT b.id, c.id FROM books b CROSS JOIN categories c
WHERE (b.title = 'El ingenioso hidalgo Don Quijote de la Mancha' AND c.name IN ('Clásicos', 'Novela Histórica'))
   OR (b.title = 'Matilda' AND c.name IN ('Fantasía', 'Clásicos'))
   OR (b.title = '1984' AND c.name IN ('Ciencia Ficción', 'Clásicos'))
   OR (b.title = 'Orgullo y prejuicio' AND c.name IN ('Clásicos', 'Novela Histórica'))
   OR (b.title = 'Rebelión en la granja' AND c.name IN ('Clásicos', 'Ensayo'))
   OR (b.title = 'Matar a un ruiseñor' AND c.name IN ('Clásicos', 'Thriller'))
   OR (b.title = 'El alquimista' AND c.name IN ('Fantasía', 'Clásicos'))
   OR (b.title = 'Un mundo feliz' AND c.name IN ('Ciencia Ficción', 'Clásicos'))
   OR (b.title = 'El gran Gatsby' AND c.name IN ('Clásicos', 'Novela Histórica'))
   OR (b.title = 'La carretera' AND c.name IN ('Ciencia Ficción', 'Thriller'));