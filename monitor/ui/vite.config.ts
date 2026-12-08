import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react()],
  css: { transformer: 'lightningcss', lightningcss: { drafts: { customMedia: true } } },
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8082',
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
    },
  },
});
