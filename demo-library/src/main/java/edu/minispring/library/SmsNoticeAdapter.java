package edu.minispring.library;

public class SmsNoticeAdapter implements NoticeSender {
    private final LegacySmsClient client;

    public SmsNoticeAdapter(LegacySmsClient client) {
        this.client = client;
    }

    @Override
    public void send(String recipient, String message) {
        if (!client.pushText(recipient, message)) {
            throw new NoticeSendException("Legacy SMS client rejected the notification");
        }
    }
}
