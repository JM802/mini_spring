package edu.minispring.library;

import java.util.ArrayList;
import java.util.List;

public class InMemoryBorrowRecordStore implements BorrowRecordStore {
    private final List<BorrowRecord> records = new ArrayList<>();

    @Override
    public void save(BorrowRecord record) {
        records.add(record);
    }

    @Override
    public List<BorrowRecord> findAll() {
        return List.copyOf(records);
    }
}
