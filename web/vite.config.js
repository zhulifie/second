import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/user-api': {
        target: process.env.VITE_USER_PROXY || 'http://127.0.0.1:8081',
        changeOrigin: true,
        rewrite: (p) => p.replace(/^\/user-api/, '')
      },
      '/admin-api': {
        target: process.env.VITE_ADMIN_PROXY || 'http://127.0.0.1:8082',
        changeOrigin: true,
        rewrite: (p) => p.replace(/^\/admin-api/, '')
      }
    }
  }
})
