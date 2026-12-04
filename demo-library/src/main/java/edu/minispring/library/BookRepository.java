package edu.minispring.library;

public interface BookRepository { Book findById(String bookId); void save(Book book); }
