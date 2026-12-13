package edu.minispring.library;

public class NoticeListener implements BorrowListener {
    private final NoticeSender sender;

    public NoticeListener(NoticeSender sender) {
        this.sender = sender;
    }

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        BorrowRecord record = event.record();
        String message = "借阅成功:" + record.bookId() + ":" + record.loanDays();
        sender.send(event.request().readerId(), message);
    }
}
