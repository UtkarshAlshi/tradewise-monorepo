function toNumber(value: number | string | null | undefined) {
  const numeric = typeof value === "string" ? Number(value) : value ?? 0;
  return Number.isFinite(numeric) ? numeric : 0;
}

export function formatCurrency(value: number | string | null | undefined) {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
    maximumFractionDigits: 2,
  }).format(toNumber(value));
}

export function formatNumber(value: number | string | null | undefined, maximumFractionDigits = 4) {
  return new Intl.NumberFormat("en-US", { maximumFractionDigits }).format(toNumber(value));
}

export function formatPercent(value: number | string | null | undefined, { signed = false } = {}) {
  const numeric = toNumber(value);
  const sign = signed && numeric > 0 ? "+" : "";
  return `${sign}${numeric.toFixed(2)}%`;
}

export function formatDateTime(value: string | null | undefined) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat("en-US", { dateStyle: "medium", timeStyle: "short" }).format(date);
}

export function formatDate(value: string | null | undefined) {
  if (!value) return "—";
  const date = new Date(value.length === 10 ? `${value}T00:00:00` : value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat("en-US", { dateStyle: "medium" }).format(date);
}

/** yyyy-MM-dd in the browser's local time zone. */
export function toDateInputValue(date: Date) {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** yyyy-MM-ddTHH:mm in the browser's local time zone, for datetime-local inputs. */
export function toDateTimeInputValue(date: Date) {
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${toDateInputValue(date)}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function toneOf(value: number | string | null | undefined) {
  const numeric = toNumber(value);
  return numeric > 0 ? "positive" : numeric < 0 ? "negative" : "neutral";
}

export function toneClass(value: number | string | null | undefined) {
  const tone = toneOf(value);
  return tone === "positive" ? "text-emerald-400" : tone === "negative" ? "text-red-400" : "text-slate-200";
}
