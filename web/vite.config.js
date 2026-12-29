import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { VitePWA } from 'vite-plugin-pwa'

// Relative base ('./') keeps the production bundle portable across Vercel,
// Netlify, and GitHub Pages project sites (https://<user>.github.io/<repo>).
// Override with VITE_BASE=/custom-path/ when serving from a fixed sub-path.
export default defineConfig({
  base: process.env.VITE_BASE ?? './',
  plugins: [
    react(),
    tailwindcss(),
    VitePWA({
      registerType: 'autoUpdate',
      workbox: {
        globPatterns: ['**/*.{js,css,html,ico,png,svg,woff2,ttf}'],
        navigateFallbackDenylist: [/^\/api\//],
      },
      manifest: {
        name: 'AmriGO — AUMS Companion',
        short_name: 'AmriGO',
        start_url: '/',
        display: 'standalone',
        background_color: '#0C1215',
        theme_color: '#0C1215',
        lang: 'en',
        dir: 'ltr',
        categories: ['education', 'productivity'],
        icons: [
          {
            src: '/icons/icon-192.png',
            sizes: '192x192',
            type: 'image/png',
            purpose: 'any',
          },
          {
            src: '/icons/icon-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'any',
          },
          {
            src: '/icons/icon-maskable-512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
      includeAssets: ['favicon.svg', 'apple-touch-icon.png', 'favicon-32.png'],
    }),
  ],
  server: {
    port: 3000,
    host: true,
    // Dev proxy: forward /api/* to a separate vercel dev instance (port 3001)
    // that runs only the API serverless functions.
    proxy: {
      '/api': {
        target: 'http://localhost:3001',
        changeOrigin: true,
        headers: {
          'Access-Control-Allow-Origin': '*',
          'Access-Control-Allow-Credentials': 'true',
        },
      },
    },
  },
  build: {
    outDir: 'dist',
    assetsDir: 'assets',
    sourcemap: false,
  },
})
