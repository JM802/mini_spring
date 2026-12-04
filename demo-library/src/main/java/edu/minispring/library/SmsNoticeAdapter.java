package edu.minispring.library;

public class SmsNoticeAdapter implements NoticeSender {
    public SmsNoticeAdapter(LegacySmsClient client) {}
    public void send(String recipient, String message) {
        throw new UnsupportedOperationException();
    }

}
