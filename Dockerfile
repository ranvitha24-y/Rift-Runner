FROM gradle:9.8.0-jdk17 AS build

WORKDIR /game
COPY . .
RUN chmod +x ./gradlew \
    && ./gradlew --no-daemon :teavm:gdx_teavm_web_wasm_release_build

FROM node:22-alpine AS runtime

ENV NODE_ENV=production
WORKDIR /srv
COPY --from=build /game/teavm/build/dist/wasm/release/webapp/ /srv/

RUN cat > /server.js <<'EOF'
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');

const root = '/srv';
const types = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.wasm': 'application/wasm',
  '.json': 'application/json; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ogg': 'audio/ogg',
  '.mp3': 'audio/mpeg',
  '.wav': 'audio/wav',
};

http.createServer((req, res) => {
  let pathname;
  try {
    pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
  } catch {
    res.writeHead(400).end('Bad request');
    return;
  }
  let file = path.resolve(root, `.${pathname}`);
  if (file !== root && !file.startsWith(root + path.sep)) {
    res.writeHead(403).end('Forbidden');
    return;
  }
  try {
    if (fs.statSync(file).isDirectory()) file = path.join(file, 'index.html');
    const body = fs.readFileSync(file);
    res.writeHead(200, { 'Content-Type': types[path.extname(file).toLowerCase()] || 'application/octet-stream' });
    res.end(body);
  } catch {
    res.writeHead(404).end('Not found');
  }
}).listen(Number(process.env.PORT) || 10000, '0.0.0.0');
EOF

EXPOSE 10000
CMD ["node", "/server.js"]
