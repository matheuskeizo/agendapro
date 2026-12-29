import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  server: {
    // o navegador fala só com o Vite, então a API não precisa liberar CORS
    proxy: {
      '/api': {
        target: process.env.API_URL ?? 'http://localhost:8081',
        rewrite: (caminho) => caminho.replace(/^\/api/, ''),
      },
    },
  },
  test: { environment: 'jsdom', restoreMocks: true },
})
