// Dev: "/api" is proxied to localhost:8080 by Vite.
// Prod: set VITE_API_URL to the deployed backend URL.
export const API_BASE = import.meta.env.VITE_API_URL || "/api";

async function handle(res) {
  if (res.ok) return res.json();
  let message = `Request failed (${res.status})`;
  try {
    const body = await res.json();
    if (body.message) message = body.message;
  } catch {
    /* ignore */
  }
  throw new Error(message);
}

export const imageUrl = (id) => `${API_BASE}/images/${id}`;

export async function uploadImage(file) {
  const form = new FormData();
  form.append("file", file);
  const res = await fetch(`${API_BASE}/images`, { method: "POST", body: form });
  return handle(res);
}

export async function transform(id, op, params = {}) {
  const qs = new URLSearchParams(params).toString();
  const res = await fetch(`${API_BASE}/images/${id}/${op}${qs ? "?" + qs : ""}`, {
    method: "POST",
  });
  return handle(res);
}

export async function downloadImage(id, filename) {
  const res = await fetch(imageUrl(id));
  if (!res.ok) throw new Error("Download failed");
  const blob = await res.blob();
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = filename || `image-${id}.png`;
  a.click();
  URL.revokeObjectURL(a.href);
}
