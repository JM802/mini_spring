package edu.minispring.library;

public class DefaultBorrowPolicyRouter implements BorrowPolicyRouter {
    public DefaultBorrowPolicyRouter(StudentPolicy student, TeacherPolicy teacher) {}
    public BorrowPolicy route(ReaderType type) {
        throw new UnsupportedOperationException();
    }

}
