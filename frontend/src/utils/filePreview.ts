export function isGoogleWorkspaceFile(mimeType?: string | null): boolean {
  if (!mimeType) return false;
  const lower = mimeType.toLowerCase();
  return (
    lower.startsWith('application/vnd.google-apps.') &&
    lower !== 'application/vnd.google-apps.folder'
  );
}

export function getGoogleWorkspaceUrl(file: {
  mimeType?: string | null;
  pathOrUrl?: string | null;
  sourceFileId?: string | null;
}): string | null {
  if (file.pathOrUrl && /^https?:\/\//i.test(file.pathOrUrl)) {
    return file.pathOrUrl;
  }

  if (!file.sourceFileId) return null;

  const mime = (file.mimeType || '').toLowerCase();
  if (mime === 'application/vnd.google-apps.document') {
    return `https://docs.google.com/document/d/${file.sourceFileId}/edit`;
  }
  if (mime === 'application/vnd.google-apps.spreadsheet') {
    return `https://docs.google.com/spreadsheets/d/${file.sourceFileId}/edit`;
  }
  if (mime === 'application/vnd.google-apps.presentation') {
    return `https://docs.google.com/presentation/d/${file.sourceFileId}/edit`;
  }
  return `https://drive.google.com/file/d/${file.sourceFileId}/view`;
}
