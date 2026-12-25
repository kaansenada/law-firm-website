import { defineConfig } from 'astro/config';
import react from '@astrojs/react';
import sitemap from '@astrojs/sitemap';

// WHY: the production domain is not decided yet; SITE_URL overrides this placeholder at build time.
const site = process.env.SITE_URL ?? 'https://www.example.com';

export default defineConfig({
  site,
  output: 'static',
  trailingSlash: 'never',
  build: {
    format: 'file',
  },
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
