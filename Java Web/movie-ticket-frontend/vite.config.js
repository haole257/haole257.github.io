import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    host: '127.0.0.1',
    port: 5173,
    proxy: {
      // 开发环境通过 Vite 代理转发，避免跨域，前端不直接访问数据库
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/upload': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  }
})
