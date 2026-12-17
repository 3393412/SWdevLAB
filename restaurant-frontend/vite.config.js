import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import mkcert from 'vite-plugin-mkcert'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), mkcert()],
  server: {
    https: {},    // IMPORTANT: the __Host- cookie needs HTTPS
    port: 3001,
    strictPort: true, // CORS on the backend only allows https://localhost:3001
  },
})
