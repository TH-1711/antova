// Cloudflare Pages: chuyển /api/* sang backend, để frontend và API cùng một origin.
// BACKEND_URL đặt trong phần biến môi trường của Pages.
export function onRequest({ request, env }) {
  const { pathname, search } = new URL(request.url);
  return fetch(new Request(new URL(pathname + search, env.BACKEND_URL), request));
}
