const rawBaseUrl = import.meta.env.VITE_API_BASE_URL || "";

// Every call is written as `${API_BASE_URL}api/...`, so guarantee exactly one trailing slash.
export const API_BASE_URL = rawBaseUrl.endsWith("/") ? rawBaseUrl : `${rawBaseUrl}/`;

/**
 * The API stores and returns times in UTC without a zone suffix (e.g. "2026-01-01T10:00:00").
 * `new Date()` would read those as local time, so mark them as UTC first.
 */
export const parseServerDate = (value) => {
  if (!value) return null;
  if (value instanceof Date) return value;
  const text = String(value);
  const hasZone = /([zZ]|[+-]\d{2}:?\d{2})$/.test(text);
  return new Date(hasZone ? text : `${text}Z`);
};

/** Converts an <input type="datetime-local"> value (viewer's local time) to a UTC string for the API. */
export const localInputToUtc = (value) => {
  if (!value) return value;
  return new Date(value).toISOString().slice(0, 19);
};

/** Converts a UTC time from the API into the value an <input type="datetime-local"> expects. */
export const utcToLocalInput = (value) => {
  const date = parseServerDate(value);
  if (!date || Number.isNaN(date.getTime())) return "";
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
};

/** Same rule the API uses to grade answers. */
export const answersMatch = (a, b) =>
  a != null && b != null && String(a).trim().toLowerCase() === String(b).trim().toLowerCase();
