package edu.minispring.library;

import java.util.HashMap;
import java.util.Map;

public class InMemoryBookRepository implements BookRepository {
    private final Map<String, Book> books = new HashMap<>();

    @Override
    public Book findById(String bookId) {
        Book book = books.get(bookId);
        if (book == null) {
            throw new BookNotFoundException("Book not found: " + bookId);
        }
        return book;
    }

    @Override
    public void save(Book book) {
        books.put(book.getId(), book);
    }
}
