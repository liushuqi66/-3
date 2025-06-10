import { defineConfig, type Plugin } from 'vite'
import react from '@vitejs/plugin-react'

function serverUrlLogger(): Plugin {
  return {
    name: 'server-url-logger',
    configureServer(server) {
      server.httpServer?.once('listening', () => {
        const address = server.httpServer!.address()
        const host = typeof address === 'object' ? address.address : 'localhost'
        const port = typeof address === 'object' ? address.port : 3000
        const localUrl = `http://${host === '::' ? 'localhost' : host}:${port}`
        console.log(`\n  🎮 前端服务已启动: ${localUrl}\n`)
      })
    },
  }
}

export default defineConfig({
  plugins: [react(), serverUrlLogger()],
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/ws': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        ws: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: false,
  },
})
