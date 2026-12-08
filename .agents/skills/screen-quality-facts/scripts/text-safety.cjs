"use strict";

// 明らかな入力本文・資格情報の構造は表示しない。未知の形式の完全検出はできない。
function safeText(value) {
  if (
    typeof value !== "string" ||
    value.length > 1024 ||
    /[\u0000-\u001f\u007f]/u.test(value)
  )
    return false;
  if (/(?:\{|\[)\s*["'][^"']{1,100}["']\s*:/u.test(value)) return false;
  if (
    /(?:password|passwd|pwd|pw|token|cookie|authorization|secret|api[_-]?key|session[_-]?id|csrf|パスワード|認証情報|秘密鍵)\s*["']?\s*[:=：＝]\s*["']?\S+/iu.test(
      value,
    )
  )
    return false;
  if (/\b(?:bearer|basic)\s+[A-Za-z0-9+/_=.\-]{8,}/iu.test(value)) return false;
  if (/-----BEGIN [A-Z ]*PRIVATE KEY-----/u.test(value)) return false;
  return true;
}
function safeValue(value) {
  return (
    value === null ||
    typeof value === "number" ||
    typeof value === "boolean" ||
    safeText(value) ||
    (Array.isArray(value) && value.every(safeText))
  );
}
module.exports = { safeText, safeValue };
