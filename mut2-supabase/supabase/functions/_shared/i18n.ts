export const SUPPORTED_LOCALES = ["en", "es", "ar", "fr", "ja", "tl"] as const;
export type Locale = (typeof SUPPORTED_LOCALES)[number];

const MESSAGES: Record<Locale, Record<string, string>> = {
  en: {
    method_not_allowed: "Method not allowed.",
    unauthorized: "Please sign in to continue.",
    invalid_json: "The request body is not valid JSON.",
    caption_too_long: "Captions can be at most 2200 characters.",
    save_failed: "We could not save your post. Please try again.",
    invalid_media: "Choose a valid photo or video.",
    invalid_storage_path: "That media file is not in your upload folder.",
    empty_post: "Add a caption or media to post.",
  },
  es: {
    method_not_allowed: "Método no permitido.",
    unauthorized: "Inicia sesión para continuar.",
    invalid_json: "El cuerpo de la solicitud no es JSON válido.",
    caption_too_long: "Los pies de foto pueden tener como máximo 2200 caracteres.",
    save_failed: "No pudimos guardar tu publicación. Inténtalo de nuevo.",
    invalid_media: "Elige una foto o video válido.",
    invalid_storage_path: "Ese archivo no está en tu carpeta de subida.",
    empty_post: "Añade un pie de foto o contenido para publicar.",
  },
  ar: {
    method_not_allowed: "الطريقة غير مسموح بها.",
    unauthorized: "يرجى تسجيل الدخول للمتابعة.",
    invalid_json: "نص الطلب ليس بصيغة JSON صالحة.",
    caption_too_long: "يمكن أن يحتوي التعليق على 2200 حرف كحد أقصى.",
    save_failed: "تعذّر حفظ منشورك. يرجى المحاولة مرة أخرى.",
    invalid_media: "اختر صورة أو فيديو صالحًا.",
    invalid_storage_path: "هذا الملف ليس في مجلد الرفع الخاص بك.",
    empty_post: "أضف تعليقًا أو وسائط للنشر.",
  },
  fr: {
    method_not_allowed: "Méthode non autorisée.",
    unauthorized: "Veuillez vous connecter pour continuer.",
    invalid_json: "Le corps de la requête n'est pas un JSON valide.",
    caption_too_long: "La légende ne peut pas dépasser 2200 caractères.",
    save_failed: "Impossible d'enregistrer votre publication. Réessayez.",
    invalid_media: "Choisissez une photo ou une vidéo valide.",
    invalid_storage_path: "Ce fichier n'est pas dans votre dossier de téléversement.",
    empty_post: "Ajoutez une légende ou un média pour publier.",
  },
  ja: {
    method_not_allowed: "このメソッドは許可されていません。",
    unauthorized: "続行するにはログインしてください。",
    invalid_json: "リクエストの本文が有効なJSONではありません。",
    caption_too_long: "キャプションは2200文字までです。",
    save_failed: "投稿を保存できませんでした。もう一度お試しください。",
    invalid_media: "有効な写真または動画を選んでください。",
    invalid_storage_path: "そのファイルはあなたのアップロードフォルダにありません。",
    empty_post: "投稿するにはキャプションまたはメディアを追加してください。",
  },
  tl: {
    method_not_allowed: "Hindi pinapayagan ang paraan na ito.",
    unauthorized: "Mag-sign in para magpatuloy.",
    invalid_json: "Hindi valid na JSON ang request body.",
    caption_too_long: "Hanggang 2200 karakter lang ang caption.",
    save_failed: "Hindi na-save ang post mo. Subukan ulit.",
    invalid_media: "Pumili ng tamang larawan o video.",
    invalid_storage_path: "Wala sa iyong upload folder ang file na iyon.",
    empty_post: "Maglagay ng caption o media para mag-post.",
  },
};

/** Picks the first supported language from an Accept-Language header, or English. */
export function pickLocale(header: string | null): Locale {
  if (!header) return "en";
  for (const part of header.split(",")) {
    const tag = part.split(";")[0].trim().toLowerCase().split("-")[0];
    if ((SUPPORTED_LOCALES as readonly string[]).includes(tag)) {
      return tag as Locale;
    }
  }
  return "en";
}

export function t(locale: Locale, key: string): string {
  return MESSAGES[locale][key] ?? MESSAGES.en[key] ?? key;
}
