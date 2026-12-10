package edu.minispring.library;

public class DefaultBorrowPolicyRouter implements BorrowPolicyRouter {
    private final StudentPolicy student;
    private final TeacherPolicy teacher;

    public DefaultBorrowPolicyRouter(StudentPolicy student, TeacherPolicy teacher) {
        this.student = student;
        this.teacher = teacher;
    }

    @Override
    public BorrowPolicy route(ReaderType type) {
        if (type == null) {
            throw new IllegalArgumentException("借阅人类型不能为 null");
        }
        return switch (type) {
            case STUDENT -> student;
            case TEACHER -> teacher;
        };
    }
}
