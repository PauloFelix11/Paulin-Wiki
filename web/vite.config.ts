import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// base './': funciona em https://<usuario>.github.io/<repositorio>/ sem saber o nome do repositório.
export default defineConfig({
  base: './',
  plugins: [react()],
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test-setup.ts'],
  },
})
