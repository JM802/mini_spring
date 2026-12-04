package edu.minispring.library;

public interface BorrowRecordStore { void save(BorrowRecord record); java.util.List<BorrowRecord> findAll(); }
