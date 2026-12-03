package com.unifile.core.constant;

/**
 * Hằng số bảo mật và mã hóa credentials (AES-256-GCM).
 */
public final class SecurityConstants {

    private SecurityConstants() {
    }

    public static final String CREDENTIAL_PREFIX = "enc:v1:";
    public static final int GCM_IV_LENGTH = 12;
    public static final int GCM_TAG_BITS = 128;
    public static final String DEV_CREDENTIALS_KEY = "unifile-dev-only-key-change-me";
}
