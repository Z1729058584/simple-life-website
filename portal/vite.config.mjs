export default {
  cacheDir: '../.local-downloads/vite-cache',
  plugins: [{
    name: 'block-legacy-downloads',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const pathname = req.url?.split('?')[0];
        if (!pathname?.startsWith('/downloads/')) return next();
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' }).end('请先登录并领取桌宠');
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
