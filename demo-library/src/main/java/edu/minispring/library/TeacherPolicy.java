package edu.minispring.library;

public class TeacherPolicy implements BorrowPolicy {
    @Override
    public int loanDays() {
        return 30;
    }
}
