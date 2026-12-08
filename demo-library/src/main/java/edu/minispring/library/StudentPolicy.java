package edu.minispring.library;

public class StudentPolicy implements BorrowPolicy {
    @Override
    public int loanDays() {
        return 14;
    }
}
