// Cloudflare Pages advanced-mode worker for minichrome.pages.dev.
// The site is one static HTML file with an EN/PT switch; this worker only
// rewrites the canonical and og:url for the Portuguese URL (/?lang=pt) on the
// server, so crawlers that do not run JavaScript still see the right tags.
// Every other request is served straight from the static assets.

const HOME = "https://minichrome.pages.dev/";
const PT = "https://minichrome.pages.dev/?lang=pt";

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    // The worker source itself is not part of the site.
    if (url.pathname === "/_worker.js") return new Response("Not found", { status: 404 });
    const response = await env.ASSETS.fetch(request);
    const type = response.headers.get("content-type") || "";

    if (url.pathname === "/" && url.searchParams.get("lang") === "pt" && type.includes("text/html")) {
      let html = await response.text();
      html = html
        .replace(`<link rel="canonical" href="${HOME}">`, `<link rel="canonical" href="${PT}">`)
        .replace(`<meta property="og:url" content="${HOME}">`, `<meta property="og:url" content="${PT}">`)
        .replace('<html lang="en">', '<html lang="pt-BR">');
      const headers = new Headers(response.headers);
      headers.delete("content-length");
      return new Response(html, { status: response.status, headers });
    }

    return response;
  },
};
