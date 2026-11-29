import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Em desenvolvimento, as chamadas para /api vao para o API Gateway do docker compose,
    // evitando problema de CORS.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['src/teste/configuracao.ts'],
    restoreMocks: true,
    coverage: {
      provider: 'v8',
      // lcov e lido pelo SonarCloud (frontend/sonar-project.properties).
      reporter: ['text-summary', 'lcov'],
      include: ['src/**/*.{ts,tsx}'],
      exclude: ['src/main.tsx', 'src/teste/**', 'src/**/*.test.{ts,tsx}'],
    },
  },
})
