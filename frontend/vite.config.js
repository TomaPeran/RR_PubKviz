import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { networkInterfaces } from 'node:os'
import { spawn } from 'node:child_process'
import { existsSync } from 'node:fs'

const PORT = 5173

/**
 * IPv4 adrese ovog računala u lokalnoj mreži, za QR kod (mobiteli ne mogu otvoriti "localhost").
 * Wi-Fi ide prvi; virtualni adapteri (WSL, Docker, VirtualBox na 192.168.56.x) idu na kraj.
 */
function lanOrigins() {
  const rank = ([name, a]) => (/wi-?fi|wlan|wireless/i.test(name) ? 0
    : /vethernet|wsl|docker|virtual|vbox|vmware/i.test(name) || a.address.startsWith('192.168.56.') ? 2 : 1)
  return Object.entries(networkInterfaces())
    .flatMap(([name, list]) => (list ?? []).map((a) => [name, a]))
    .filter(([, a]) => a.family === 'IPv4' && !a.internal)
    .sort((x, y) => rank(x) - rank(y))
    .map(([, a]) => `http://${a.address}:${PORT}`)
}

/** cloudflared iz PATH-a ili iz uobičajene mape instalacije na Windowsima (winget). */
function cloudflaredPath() {
  const candidates = ['C:/Program Files (x86)/cloudflared/cloudflared.exe', 'C:/Program Files/cloudflared/cloudflared.exe']
  return candidates.find((p) => existsSync(p)) ?? 'cloudflared'
}

/**
 * `npm run dev:tunnel`: uz Vite pokreće i Cloudflare Tunnel (javna HTTPS adresa, radi s bilo koje mreže)
 * i daje njegovu adresu na /__public-url. QR stranica je odatle uzima sama, pa je organizator ne upisuje.
 * U običnom `npm run dev` /__public-url vraća null i QR koristi adresu računala u lokalnoj mreži.
 */
function tunnelPlugin(enabled) {
  let publicUrl = null
  return {
    name: 'pubkviz-tunnel',
    configureServer(server) {
      server.middlewares.use('/__public-url', (_req, res) => {
        res.setHeader('Content-Type', 'application/json')
        res.setHeader('Cache-Control', 'no-store')
        res.end(JSON.stringify({ url: publicUrl }))
      })
      if (!enabled) return

      const child = spawn(cloudflaredPath(), ['tunnel', '--no-autoupdate', '--url', `http://localhost:${PORT}`],
        { windowsHide: true })
      const onOutput = (chunk) => {
        const found = String(chunk).match(/https:\/\/[a-z0-9-]+\.trycloudflare\.com/)
        if (found && found[0] !== publicUrl) {
          publicUrl = found[0]
          server.config.logger.info(`\n  ➜  Tunel (za mobitele): ${publicUrl}\n`)
        }
      }
      child.stdout.on('data', onOutput)
      child.stderr.on('data', onOutput)
      child.on('error', () => server.config.logger.error(
        '  Tunel se nije pokrenuo: cloudflared nije instaliran (winget install --id Cloudflare.cloudflared).'))
      child.on('exit', () => { publicUrl = null })
      const stop = () => { if (!child.killed) child.kill() }
      server.httpServer?.on('close', stop)
      process.once('exit', stop)
    },
  }
}

export default defineConfig(({ mode }) => ({
  plugins: [react(), tunnelPlugin(mode === 'tunnel')],
  define: {
    __LAN_ORIGINS__: JSON.stringify(lanOrigins()),
  },
  server: {
    port: PORT,
    // Dostupno i drugim uređajima u istoj mreži (mobiteli timova skeniraju QR kod).
    host: true,
    // Javna adresa preko Cloudflare Tunnela (npm run dev:tunnel),
    // za mreže na kojima se mobiteli ne mogu spojiti izravno na laptop.
    allowedHosts: ['.trycloudflare.com'],
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        // Mobitel otvara aplikaciju preko IP adrese ili tunela, pa preglednik uz POST šalje Origin te adrese,
        // a backend (CorsConfig) dopušta samo localhost i odbija zahtjev s 403. Kad je Origin ista adresa
        // kao stranica, zahtjev nije s druge stranice, pa Origin uklanjamo; tuđe stranice i dalje provjerava CORS.
        configure(proxy) {
          proxy.on('proxyReq', (proxyReq, req) => {
            const origin = req.headers.origin
            const host = req.headers['x-forwarded-host'] ?? req.headers.host
            let sameSite = false
            try { sameSite = !!origin && !!host && new URL(origin).host === host } catch { /* npr. "Origin: null" */ }
            if (sameSite || origin === 'null') proxyReq.removeHeader('origin')
          })
          // Neuspjeli API zahtjevi s drugih uređaja (mobitela), za lakše traženje grešaka.
          proxy.on('proxyRes', (proxyRes, req) => {
            if (proxyRes.statusCode >= 400 && !/^(localhost|127\.0\.0\.1)(:|$)/.test(req.headers.host ?? '')) {
              console.log(`[mobitel] ${req.method} ${req.url} -> ${proxyRes.statusCode}`
                + ` | host=${req.headers.host} origin=${req.headers.origin ?? '-'} ua=${(req.headers['user-agent'] ?? '').slice(0, 80)}`)
            }
          })
        },
      },
    },
  },
}))
