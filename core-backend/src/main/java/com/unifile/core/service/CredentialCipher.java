package com.unifile.core.service;

import com.unifile.core.constant.SecurityConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Mã hóa AES-256-GCM cho credentials (OAuth token) lưu trong DB (NFR-05).
 * Khóa lấy từ biến môi trường CREDENTIALS_KEY (băm SHA-256 thành 32 byte).
 */
@Component
@Slf4j
public class CredentialCipher {

    private final SecretKeySpec keySpec;
    private final SecureRandom random = new SecureRandom();

    public CredentialCipher(@Value("${app.security.credentials-key:}") String key) {
        String effective = key;
        if (!StringUtils.hasText(effective)) {
            log.warn("CREDENTIALS_KEY chưa được cấu hình, dùng khóa DEV mặc định. KHÔNG dùng ở môi trường thật!");
            effective = SecurityConstants.DEV_CREDENTIALS_KEY;
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(effective.getBytes(StandardCharsets.UTF_8));
            this.keySpec = new SecretKeySpec(hash, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("Không thể khởi tạo khóa mã hóa credentials", e);
        }
    }

    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            byte[] iv = new byte[SecurityConstants.GCM_IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(SecurityConstants.GCM_TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buf = ByteBuffer.allocate(iv.length + cipherText.length);
            buf.put(iv).put(cipherText);
            return SecurityConstants.CREDENTIAL_PREFIX + Base64.getEncoder().encodeToString(buf.array());
        } catch (Exception e) {
            throw new IllegalStateException("Mã hóa credentials thất bại", e);
        }
    }

    /** Giải mã; giá trị cũ chưa mã hóa (không có prefix) được trả nguyên để tương thích ngược. */
    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(SecurityConstants.CREDENTIAL_PREFIX)) {
            return stored;
        }
        try {
            byte[] all = Base64.getDecoder().decode(stored.substring(SecurityConstants.CREDENTIAL_PREFIX.length()));
            byte[] iv = new byte[SecurityConstants.GCM_IV_LENGTH];
            System.arraycopy(all, 0, iv, 0, SecurityConstants.GCM_IV_LENGTH);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(SecurityConstants.GCM_TAG_BITS, iv));
            byte[] plain = cipher.doFinal(all, SecurityConstants.GCM_IV_LENGTH, all.length - SecurityConstants.GCM_IV_LENGTH);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Giải mã credentials thất bại (sai CREDENTIALS_KEY?)", e);
        }
    }
}
