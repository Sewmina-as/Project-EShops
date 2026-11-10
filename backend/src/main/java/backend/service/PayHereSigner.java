package backend.service;

import backend.config.AppProperties;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Creates and verifies PayHere signatures (MD5 is mandated by PayHere, not our choice).
 *
 * <pre>
 * checkout hash     = UPPER(MD5(merchant_id + order_id + amount + currency + UPPER(MD5(merchant_secret))))
 * notification sig  = UPPER(MD5(merchant_id + order_id + payhere_amount + payhere_currency + status_code + UPPER(MD5(merchant_secret))))
 * </pre>
 * The amount must be formatted with two decimals ("2350.00"). The secret never leaves the server.
 * Signatures are compared in constant time.
 */
@Component
public class PayHereSigner {

    private final String merchantId;
    private final String hashedSecret;

    public PayHereSigner(AppProperties props) {
        this.merchantId = props.payments().merchantId();
        this.hashedSecret = md5Upper(props.payments().merchantSecret());
    }

    /** @return the merchant id used in signatures */
    public String merchantId() {
        return merchantId;
    }

    /** @return the hash the checkout form must carry */
    public String checkoutHash(String orderRef, String amount, String currency) {
        return md5Upper(merchantId + orderRef + amount + currency + hashedSecret);
    }

    /** @return the signature PayHere puts into a notification with these values */
    public String notificationSignature(String notifyMerchantId, String orderRef, String amount, String currency,
                                        String statusCode) {
        return md5Upper(notifyMerchantId + orderRef + amount + currency + statusCode + hashedSecret);
    }

    /** @return true if {@code receivedSignature} matches the expected value (constant-time comparison) */
    public boolean verifyNotification(String notifyMerchantId, String orderRef, String amount, String currency,
                                      String statusCode, String receivedSignature) {
        String expected = notificationSignature(notifyMerchantId, orderRef, amount, currency, statusCode);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                receivedSignature.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
    }

    private static String md5Upper(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 is not available", e);
        }
    }
}
