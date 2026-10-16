import { createReadStream, existsSync, statSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const archiveName = 'XiaoQiangPet-v2.12.15-windows-x64.zip';
const archivePath = resolve(fileURLToPath(new URL('..', import.meta.url)), '.local-downloads', archiveName);

export default {
  cacheDir: '../.local-downloads/vite-cache',
  plugins: [{
    name: 'local-desktop-download',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const pathname = req.url?.split('?')[0];
        if (!pathname?.startsWith('/downloads/')) return next();
        if (pathname !== `/downloads/${archiveName}`) {
          res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }).end('安装包不存在');
          return;
        }
        if (!['GET', 'HEAD'].includes(req.method)) {
          res.writeHead(405).end();
          return;
        }
        if (!existsSync(archivePath)) {
          res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }).end('本地安装包尚未准备好');
          return;
        }
        res.writeHead(200, {
          'Content-Type': 'application/zip',
          'Content-Disposition': `attachment; filename="${archiveName}"`,
          'Content-Length': statSync(archivePath).size,
          'X-Content-Type-Options': 'nosniff'
        });
        if (req.method === 'HEAD') res.end();
        else createReadStream(archivePath).pipe(res);
      });
    }
  }],
  server: {
    host: '127.0.0.1',
    port: 4174,
    strictPort: true,
    proxy: { '/api': 'http://127.0.0.1:18080' }
  }
};
