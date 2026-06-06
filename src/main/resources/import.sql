-- ============================================================
-- Seed data for bookstore-panache-next
-- 6 Authors (2 from UK), each with 2 Books (12 total)
-- ============================================================

-- Authors
INSERT INTO authors (id, name, country) VALUES (1, 'Jane Austen', 'UK');
INSERT INTO authors (id, name, country) VALUES (2, 'Charles Dickens', 'UK');
INSERT INTO authors (id, name, country) VALUES (3, 'Gabriel Garcia Marquez', 'Colombia');
INSERT INTO authors (id, name, country) VALUES (4, 'Haruki Murakami', 'Japan');
INSERT INTO authors (id, name, country) VALUES (5, 'Leo Tolstoy', 'Russia');
INSERT INTO authors (id, name, country) VALUES (6, 'Mark Twain', 'USA');

-- Books for Author 1 (Jane Austen)
INSERT INTO books (id, title, year, author_id) VALUES (7,  'Pride and Prejudice',       1813, 1);
INSERT INTO books (id, title, year, author_id) VALUES (8,  'Sense and Sensibility',     1811, 1);

-- Books for Author 2 (Charles Dickens)
INSERT INTO books (id, title, year, author_id) VALUES (9,  'Great Expectations',        1861, 2);
INSERT INTO books (id, title, year, author_id) VALUES (10, 'A Tale of Two Cities',      1859, 2);

-- Books for Author 3 (Gabriel Garcia Marquez)
INSERT INTO books (id, title, year, author_id) VALUES (11, 'One Hundred Years of Solitude', 1967, 3);
INSERT INTO books (id, title, year, author_id) VALUES (12, 'Love in the Time of Cholera',   1985, 3);

-- Books for Author 4 (Haruki Murakami)
INSERT INTO books (id, title, year, author_id) VALUES (13, 'Norwegian Wood',            1987, 4);
INSERT INTO books (id, title, year, author_id) VALUES (14, 'Kafka on the Shore',        2002, 4);

-- Books for Author 5 (Leo Tolstoy)
INSERT INTO books (id, title, year, author_id) VALUES (15, 'War and Peace',             1869, 5);
INSERT INTO books (id, title, year, author_id) VALUES (16, 'Anna Karenina',             1877, 5);

-- Books for Author 6 (Mark Twain)
INSERT INTO books (id, title, year, author_id) VALUES (17, 'The Adventures of Tom Sawyer',    1876, 6);
INSERT INTO books (id, title, year, author_id) VALUES (18, 'Adventures of Huckleberry Finn',  1884, 6);

ALTER SEQUENCE authors_SEQ RESTART WITH 1000;
ALTER SEQUENCE books_SEQ RESTART WITH 1000;