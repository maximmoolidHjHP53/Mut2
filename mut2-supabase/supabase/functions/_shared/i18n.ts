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
    invalid_post_id: "That post is not valid.",
    invalid_cursor: "The page cursor is not valid.",
    invalid_parent: "The comment you are replying to is not valid.",
    comment_empty: "Write a comment or add media to post.",
    comment_too_long: "Comments can be at most 2200 characters.",
    comment_save_failed: "We could not post your comment. Please try again.",
    comments_load_failed: "We could not load comments. Please try again.",
    post_not_found: "That post no longer exists.",
    feed_load_failed: "We could not load your feed. Please try again.",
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
    invalid_post_id: "La publicación no es válida.",
    invalid_cursor: "El cursor de la página no es válido.",
    invalid_parent: "El comentario al que respondes no es válido.",
    comment_empty: "Escribe un comentario o añade contenido.",
    comment_too_long: "Los comentarios pueden tener como máximo 2200 caracteres.",
    comment_save_failed: "No pudimos publicar tu comentario. Inténtalo de nuevo.",
    comments_load_failed: "No pudimos cargar los comentarios. Inténtalo de nuevo.",
    post_not_found: "Esa publicación ya no existe.",
    feed_load_failed: "No pudimos cargar tu feed. Inténtalo de nuevo.",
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
    invalid_post_id: "المنشور غير صالح.",
    invalid_cursor: "مؤشر الصفحة غير صالح.",
    invalid_parent: "التعليق المراد الرد عليه غير صالح.",
    comment_empty: "اكتب تعليقًا أو أضف وسائط.",
    comment_too_long: "يمكن أن يحتوي التعليق على 2200 حرف كحد أقصى.",
    comment_save_failed: "تعذّر نشر تعليقك. يرجى المحاولة مرة أخرى.",
    comments_load_failed: "تعذّر تحميل التعليقات. يرجى المحاولة مرة أخرى.",
    post_not_found: "لم يعد هذا المنشور موجودًا.",
    feed_load_failed: "تعذّر تحميل خلاصتك. يرجى المحاولة مرة أخرى.",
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
    invalid_post_id: "La publication n'est pas valide.",
    invalid_cursor: "Le curseur de page n'est pas valide.",
    invalid_parent: "Le commentaire auquel répondre n'est pas valide.",
    comment_empty: "Écrivez un commentaire ou ajoutez un média.",
    comment_too_long: "Les commentaires ne peuvent pas dépasser 2200 caractères.",
    comment_save_failed: "Impossible de publier votre commentaire. Réessayez.",
    comments_load_failed: "Impossible de charger les commentaires. Réessayez.",
    post_not_found: "Cette publication n'existe plus.",
    feed_load_failed: "Impossible de charger votre fil. Réessayez.",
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
    invalid_post_id: "投稿が無効です。",
    invalid_cursor: "ページのカーソルが無効です。",
    invalid_parent: "返信先のコメントが無効です。",
    comment_empty: "コメントを入力するか、メディアを追加してください。",
    comment_too_long: "コメントは2200文字までです。",
    comment_save_failed: "コメントを投稿できませんでした。もう一度お試しください。",
    comments_load_failed: "コメントを読み込めませんでした。もう一度お試しください。",
    post_not_found: "この投稿はすでに存在しません。",
    feed_load_failed: "フィードを読み込めませんでした。もう一度お試しください。",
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
    invalid_post_id: "Hindi valid ang post.",
    invalid_cursor: "Hindi valid ang cursor ng page.",
    invalid_parent: "Hindi valid ang comment na sasagutin.",
    comment_empty: "Magsulat ng comment o magdagdag ng media.",
    comment_too_long: "Hanggang 2200 karakter lang ang comment.",
    comment_save_failed: "Hindi na-post ang comment mo. Subukan ulit.",
    comments_load_failed: "Hindi ma-load ang mga comment. Subukan ulit.",
    post_not_found: "Wala na ang post na iyon.",
    feed_load_failed: "Hindi ma-load ang feed mo. Subukan ulit.",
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
