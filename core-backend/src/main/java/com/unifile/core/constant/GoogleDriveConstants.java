package com.unifile.core.constant;

/**
 * Hằng số liên quan đến Google Drive API và Google OAuth2.
 */
public final class GoogleDriveConstants {

    private GoogleDriveConstants() {
    }

    public static final String DRIVE_API_FILES = "https://www.googleapis.com/drive/v3/files";
    public static final String DRIVE_API_UPLOAD = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart";
    public static final String FOLDER_MIME = "application/vnd.google-apps.folder";

    public static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    public static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    public static final String GOOGLE_USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo";
    public static final String GOOGLE_DRIVE_SCOPE = "https://www.googleapis.com/auth/drive https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile";
}
