package edu.minispring.library;

public class NoticeListener implements BorrowListener {
    public NoticeListener(NoticeSender sender) {}
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        throw new UnsupportedOperationException();
    }

}
