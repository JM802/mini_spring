package edu.minispring.library;

public record BorrowRequest(String readerId, ReaderType readerType, String bookId) {}
