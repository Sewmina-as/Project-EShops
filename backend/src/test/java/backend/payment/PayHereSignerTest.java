package backend.payment;

import backend.config.AppProperties;
import backend.service.PayHereSigner;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Verifies the signatures against the formulas in PayHere's documentation, computed independently here. */
class PayHereSignerTest {

    private static final String MERCHANT_ID = "1200000";
    private static final String SECRET = "test-merchant-secret";

    private final PayHereSigner signer = signer();

    private static PayHereSigner signer() {
        AppProperties props = mock(AppProperties.class);
        when(props.payments()).thenReturn(new AppProperties.Payments(MERCHANT_ID, SECRET, true, "r", "c", "n"));
        return new PayHereSigner(props);
    }

    /** Independent implementation of the documented formula. */
    private static String md5Upper(String value) throws Exception {
        return HexFormat.of().withUpperCase()
                .formatHex(MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void checkoutHashFollowsTheDocumentedFormula() throws Exception {
        String expected = md5Upper(MERCHANT_ID + "SK-20261108-ABC234" + "2350.00" + "LKR" + md5Upper(SECRET));

        assertThat(signer.checkoutHash("SK-20261108-ABC234", "2350.00", "LKR")).isEqualTo(expected);
        assertThat(expected).hasSize(32).isEqualTo(expected.toUpperCase());
    }

    @Test
    void notificationSignatureFollowsTheDocumentedFormula() throws Exception {
        String expected = md5Upper(MERCHANT_ID + "SK-1" + "100.00" + "LKR" + "2" + md5Upper(SECRET));

        assertThat(signer.notificationSignature(MERCHANT_ID, "SK-1", "100.00", "LKR", "2")).isEqualTo(expected);
    }

    @Test
    void verifyAcceptsGenuineAndRejectsTamperedNotifications() {
        String sig = signer.notificationSignature(MERCHANT_ID, "SK-1", "100.00", "LKR", "2");

        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-1", "100.00", "LKR", "2", sig)).isTrue();
        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-1", "100.00", "LKR", "2", sig.toLowerCase())).isTrue();
        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-1", "1.00", "LKR", "2", sig)).isFalse();   // amount
        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-2", "100.00", "LKR", "2", sig)).isFalse(); // order
        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-1", "100.00", "LKR", "-2", sig)).isFalse(); // status
        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-1", "100.00", "LKR", "2", "0".repeat(32))).isFalse();
        assertThat(signer.verifyNotification(MERCHANT_ID, "SK-1", "100.00", "LKR", "2", "")).isFalse();
    }
}
