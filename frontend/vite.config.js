import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const { DEV_API_TARGET } = loadEnv(mode, process.cwd(), 'DEV_')
  const proxy = { '/api': DEV_API_TARGET || 'http://127.0.0.1:8089' }
  return { plugins: [react(), tailwindcss()], server: { proxy }, preview: { proxy } }
})
