// P-11.1 – Geliştirme sunucusu (5173), /api yönlendirmesi ve build çıktısı
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],

  // Sadece geliştirirken çalışır (npm run dev). Canlıda bu sunucu yoktur, sayfayı Spring Boot verir.
  server: {
    port: 5173,
    // 5173 doluysa başka porta geçmez, hata verir: adres her zaman aynı kalır.
    strictPort: true,
    // Tarayıcı sadece 5173'ü görür, /api isteklerini Vite backend'e taşır. Bu yüzden CORS açmak gerekmez.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },

  // npm run build: Spring Boot'un sunduğu static/ klasörüne yazar. Git'e girmez, jar'a girer (P-11.4).
  build: {
    outDir: '../target/classes/static',
    emptyOutDir: true,
  },
});
