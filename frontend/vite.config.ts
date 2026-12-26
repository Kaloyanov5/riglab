import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// "npm run dev" serves the pages on port 5173 and passes the rest to Spring Boot
export default defineConfig({
  plugins: [react()],
  server: { proxy: { '/api': 'http://localhost:8080', '/images': 'http://localhost:8080' } },
})
