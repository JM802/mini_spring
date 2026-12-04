package edu.minispring.library;

public record BorrowSucceededEvent(BorrowRequest request, BorrowRecord record) {}
