package edu.minispring.library;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class SmsNoticeAdapterTest {
    private static final String RECIPIENT = "reader-01";
    private static final String MESSAGE = "借阅成功:BK-001:14";

    @Test
    @DisplayName("T17: the legacy client receives the original recipient and message once")
    void forwardsRecipientAndMessageToLegacyClient() {
        LegacySmsClient client = new LegacySmsClient();
        NoticeSender sender = new SmsNoticeAdapter(client);

        sender.send(RECIPIENT, MESSAGE);

        assertEquals(List.of(new Delivery(RECIPIENT, MESSAGE)), client.getDeliveries());
    }

    @Test
    @DisplayName("T17, L08: a false legacy response becomes NoticeSendException")
    void throwsNoticeSendExceptionWhenLegacyClientRejectsMessage() {
        LegacySmsClient client = mock(LegacySmsClient.class);
        when(client.pushText(RECIPIENT, MESSAGE)).thenReturn(false);
        NoticeSender sender = new SmsNoticeAdapter(client);

        assertThrows(NoticeSendException.class, () -> sender.send(RECIPIENT, MESSAGE));

        verify(client).pushText(RECIPIENT, MESSAGE);
        verifyNoMoreInteractions(client);
    }
}
