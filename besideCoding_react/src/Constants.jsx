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

/**
 * Turns a failed axios request into a message a user can act on.
 * Uses the server's own `{"message": ...}` when there is one; otherwise explains what kind of
 * failure it was instead of a generic "unexpected error".
 */
export const apiErrorMessage = (err, fallback = "Something went wrong. Please try again.") => {
  const response = err?.response;
  if (!response) {
    // No reply at all: offline, DNS failure, timeout, or the free server still waking up.
    return "Can't reach the server. Check your internet connection, or wait a minute if the server is starting up, then try again.";
  }
  const { status, data } = response;
  if (data && typeof data === "object" && typeof data.message === "string" && data.message.trim()) {
    return data.message;
  }
  if (status === 403 && typeof data === "string" && data.includes("Invalid CORS request")) {
    return "This site address isn't allowed to use the server. Open the site from its main address and try again.";
  }
  if (typeof data === "string" && data.trim() && data.length < 300 && !data.trim().startsWith("<")) {
    return data.trim();   // short plain-text reply from the API (not an HTML error page)
  }
  if (status === 401) return "Please sign in first.";
  if (status === 403) return "You don't have permission to do that.";
  if (status === 404) return "That item doesn't exist anymore.";
  if (status === 409) return "That was already saved. Refresh the page to see the latest state.";
  if (status === 429) return "Too many requests. Please wait a moment and try again.";
  if (status === 502 || status === 503 || status === 504) {
    return "The server is starting up or temporarily unavailable. Please try again in a minute.";
  }
  if (status >= 500) return "Something went wrong on the server. Please try again.";
  return fallback;
};

/** Same rule the API uses to grade answers. */
export const answersMatch = (a, b) =>
  a != null && b != null && String(a).trim().toLowerCase() === String(b).trim().toLowerCase();
