import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 8086,
    strictPort: true,
    proxy: {
      '/auth': { target: 'http://localhost:8087', changeOrigin: true },
      '/api': { target: 'http://localhost:8087', changeOrigin: true },
      '/app-gateway': { target: 'http://localhost:8087', changeOrigin: true }
    }
  }
});
