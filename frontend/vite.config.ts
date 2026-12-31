import { fileURLToPath, URL } from 'node:url';
import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: {
    host: '127.0.0.1',
    port: 9005,
    strictPort: true,
    // Tạm thời: cho phép truy cập qua tunnel localhost.run.
    allowedHosts: ['.lhr.life'],
    // Cùng origin với backend nên không cần cấu hình CORS.
    proxy: { '/api': 'http://127.0.0.1:8085' },
  },
});
