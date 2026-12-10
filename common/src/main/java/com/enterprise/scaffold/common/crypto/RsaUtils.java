package com.enterprise.scaffold.common.crypto;

import javax.crypto.Cipher;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

public final class RsaUtils {
    private RsaUtils() {
    }

    public static PublicKey loadPublicKey(String pem) {
        try {
            byte[] decoded = Base64.getDecoder().decode(stripPem(pem));
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("加载 RSA 公钥失败", ex);
        }
    }

    public static PrivateKey loadPrivateKey(String pem) {
        try {
            byte[] decoded = Base64.getDecoder().decode(stripPem(pem));
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (Exception ex) {
            throw new IllegalStateException("加载 RSA 私钥失败", ex);
        }
    }

    public static String encryptBase64(PublicKey publicKey, byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            cipher.init(Cipher.ENCRYPT_MODE, publicKey);
            return Base64.getEncoder().encodeToString(cipher.doFinal(data));
        } catch (Exception ex) {
            throw new IllegalStateException("RSA 加密失败", ex);
        }
    }

    public static byte[] decryptBase64(PrivateKey privateKey, String cipherBase64) {
        try {
            Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
            cipher.init(Cipher.DECRYPT_MODE, privateKey);
            return cipher.doFinal(Base64.getDecoder().decode(cipherBase64));
        } catch (Exception ex) {
            throw new IllegalStateException("RSA 解密失败", ex);
        }
    }

    public static String encryptText(PublicKey publicKey, String text) {
        return encryptBase64(publicKey, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String stripPem(String pem) {
        String cleaned = pem.replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "");
        return cleaned.replaceAll("\\s+", "");
    }
}
