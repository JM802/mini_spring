package edu.minispring.library;

public class InMemoryBorrowRecordStore implements BorrowRecordStore {
    public void save(BorrowRecord record) {
        throw new UnsupportedOperationException();
    }

    public java.util.List<BorrowRecord> findAll() {
        throw new UnsupportedOperationException();
    }

}
