/**
 * Returns the storage path inside [bucket], for example "{uid}/photo.jpg".
 * Accepts a bare path or this project's public URL for that bucket. Anything outside
 * the caller's own folder, any traversal, any query string, and any other external
 * URL returns null.
 */
export function normalizeMediaPath(raw: string, userId: string, bucket: string): string | null {
  const publicPrefix = `${Deno.env.get("SUPABASE_URL")}/storage/v1/object/public/${bucket}/`;
  let path: string;
  if (raw.startsWith(publicPrefix)) {
    path = raw.slice(publicPrefix.length);
  } else if (raw.startsWith("http://") || raw.startsWith("https://")) {
    return null;
  } else {
    path = raw;
  }
  path = path.split("?")[0];
  if (!path.startsWith(`${userId}/`) || path.includes("..") || path.length > 512) {
    return null;
  }
  return path;
}
