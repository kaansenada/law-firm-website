import { defineConfig } from 'vite';

const PORT = 4322;

const contentSecurityPolicy = [
  "default-src 'none'",
  "script-src 'self'",
  "style-src 'self'",
  "font-src 'self'",
  "img-src 'self'",
  "connect-src 'self'",
  "base-uri 'none'",
  "form-action 'self'",
  "frame-ancestors 'none'",
].join('; ');

export default defineConfig({
  build: {
    // WHY: small files would otherwise be inlined as data: URLs, which the content security policy refuses.
    assetsInlineLimit: 0,
  },
  server: {
    port: PORT,
    strictPort: true,
    cors: false,
    proxy: {
      '/api': 'http://localhost:8081',
    },
  },
  // WHY: preview only; the dev server injects inline scripts and styles, which this policy would block.
  preview: {
    port: PORT,
    strictPort: true,
    cors: false,
    headers: {
      'Content-Security-Policy': contentSecurityPolicy,
      'X-Content-Type-Options': 'nosniff',
      'X-Frame-Options': 'DENY',
      'Referrer-Policy': 'no-referrer',
      'X-Robots-Tag': 'noindex, nofollow',
    },
  },
});
