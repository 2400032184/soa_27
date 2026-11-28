import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// ResolveNow frontend configuration.
// During development all /api requests are proxied to the Spring Cloud
// API Gateway (port 8890), so no CORS configuration is needed on the backend.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/user': { target: 'http://127.0.0.1:8890', changeOrigin: true },
      '/complaints': { target: 'http://127.0.0.1:8890', changeOrigin: true },
      '/assignments': { target: 'http://127.0.0.1:8890', changeOrigin: true },
      '/notifications': { target: 'http://127.0.0.1:8890', changeOrigin: true },
      '/api': {
        target: 'http://127.0.0.1:8890',
        changeOrigin: true,
      },
    },
  },
})