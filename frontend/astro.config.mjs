import { defineConfig } from 'astro/config';
import react from '@astrojs/react';
import sitemap from '@astrojs/sitemap';
import { loadEnv } from 'vite';
import { checkedBffBaseUrl } from './src/lib/api/baseUrl.ts';

// WHY: Astro does not load .env files before this config; loadEnv does, and real environment variables still win.
const env = loadEnv(process.env.NODE_ENV ?? 'production', process.cwd(), ['PUBLIC_', 'SITE_URL']);

// WHY: the production domain is not decided yet; SITE_URL overrides this placeholder at build time.
const site = env.SITE_URL?.trim() || 'https://www.example.com';

const bffBaseUrl = checkedBffBaseUrl(env.PUBLIC_BFF_BASE_URL);
const bffOrigin = /^https?:/.test(bffBaseUrl) ? ` ${new URL(bffBaseUrl).origin}` : '';

const securityHeaders = {
  'X-Content-Type-Options': 'nosniff',
  // WHY: the Maps embed key is referrer-restricted, so Google must still receive our origin.
  'Referrer-Policy': 'strict-origin-when-cross-origin',
  'X-Frame-Options': 'SAMEORIGIN',
  // WHY: frame-ancestors is ignored in a meta tag, so it cannot join the build-time CSP below.
  'Content-Security-Policy': "frame-ancestors 'self'",
};

export default defineConfig({
  site,
  output: 'static',
  trailingSlash: 'never',
  build: {
    format: 'file',
  },
  server: { headers: securityHeaders },
  // WHY: Astro applies this policy to built pages only, because the Vite dev server injects inline scripts.
  security: {
    csp: {
      directives: [
        "default-src 'self'",
        `connect-src 'self'${bffOrigin}`,
        'frame-src https://www.google.com',
        "object-src 'none'",
        "base-uri 'self'",
        "form-action 'self'",
      ],
    },
  },
  // WHY: no page shows code, and Shiki's inline styles would break the CSP.
  markdown: { syntaxHighlight: false },
  integrations: [react(), sitemap()],
  vite: {
    server: {
      proxy: {
        '/api': 'http://localhost:8080',
      },
    },
    preview: {
      proxy: {
        '/api': 'http://localhost:8080',
      },
    },
  },
});
