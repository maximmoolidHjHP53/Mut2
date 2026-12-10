import { t, type Locale } from "./i18n.ts";

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function isUuid(value: string): boolean {
  return UUID_PATTERN.test(value);
}

export function respond(locale: Locale, status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json",
      "content-language": locale,
    },
  });
}

export function errorResponse(locale: Locale, status: number, key: string): Response {
  return respond(locale, status, { error: t(locale, key) });
}
