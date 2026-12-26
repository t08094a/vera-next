/**
 * Shrinks a photo in the browser before the upload (spec 010 FR-020, research R6).
 *
 * Photos of phones are often larger than needed. The browser draws them at most 2000 px wide or
 * high and sends a JPEG; scanned letters keep 3500 px, so that small print stays readable (030). The server checks and re-encodes the photo anyway, so if the browser
 * cannot draw it, the original file is sent.
 */

/** Longest edge after shrinking. */
const MAX_EDGE = 2000;

/** Longest edge of a scanned letter after shrinking, as the server stores it (030 FR-020). */
export const LETTER_EDGE = 3500;

/** JPEG quality of the shrunk photo. */
const QUALITY = 0.85;

/** Largest file the server accepts. */
export const MAX_PHOTO_BYTES = 10 * 1024 * 1024;

/** Formats the server accepts. */
export const PHOTO_TYPES = ['image/jpeg', 'image/png'] as const;

/**
 * The photo to upload: shrunk if the browser can draw it, otherwise the original.
 *
 * @param file the chosen file
 * @param maxEdge the longest edge after shrinking
 * @returns the image to send
 */
export async function shrinkPhoto(file: Blob, maxEdge = MAX_EDGE): Promise<Blob> {
  if (typeof createImageBitmap !== 'function' || typeof document === 'undefined') {
    return file;
  }
  try {
    const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
    const scale = Math.min(1, maxEdge / Math.max(bitmap.width, bitmap.height));
    const canvas = document.createElement('canvas');
    canvas.width = Math.max(1, Math.round(bitmap.width * scale));
    canvas.height = Math.max(1, Math.round(bitmap.height * scale));
    const context = canvas.getContext('2d');
    if (context === null) {
      bitmap.close();
      return file;
    }
    context.fillStyle = '#fff';
    context.fillRect(0, 0, canvas.width, canvas.height);
    context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
    bitmap.close();
    const shrunk = await new Promise<Blob | null>((resolve) => {
      canvas.toBlob(resolve, 'image/jpeg', QUALITY);
    });
    return shrunk !== null && shrunk.size < file.size ? shrunk : file;
  } catch {
    return file;
  }
}
