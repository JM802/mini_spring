package edu.minispring.venue;

public class EmailNoticeSender implements NoticeSender {
    public EmailNoticeSender() {}
    public void send(String recipient, String message) {
        throw new UnsupportedOperationException();
    }

    public java.util.List<Delivery> getDeliveries() {
        throw new UnsupportedOperationException();
    }

}
