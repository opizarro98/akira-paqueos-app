// Levanta `ng serve` en el puerto FRONTEND_PORT del .env de la raíz del repo.
// Uso: npm start [-- <opciones extra de ng serve>]
// Una variable FRONTEND_PORT definida en la terminal tiene prioridad sobre el .env.
import { spawn } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { createServer } from 'node:net';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const raiz = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');
const archivoEnv = resolve(raiz, '.env');

function leerEnv(ruta) {
  if (!existsSync(ruta)) return {};
  const valores = {};
  for (const linea of readFileSync(ruta, 'utf8').split(/\r?\n/)) {
    const m = linea.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$/);
    if (m) valores[m[1]] = m[2].replace(/^(['"])(.*)\1$/, '$2');
  }
  return valores;
}

const env = { ...leerEnv(archivoEnv), ...process.env };
const puerto = Number(env.FRONTEND_PORT ?? 4200);
if (!Number.isInteger(puerto) || puerto <= 0) {
  console.error(`FRONTEND_PORT inválido: "${env.FRONTEND_PORT}"`);
  process.exit(1);
}

const origen = `http://localhost:${puerto}`;
const cors = (env.CORS_ALLOWED_ORIGINS ?? '').split(',').map((o) => o.trim());
if (env.CORS_ALLOWED_ORIGINS && !cors.includes(origen)) {
  console.warn(
    `\u26a0  ${origen} no está en CORS_ALLOWED_ORIGINS (${env.CORS_ALLOWED_ORIGINS}).\n` +
      '   El backend rechazará las peticiones del front: agréguelo en el .env y reinicie el backend.\n',
  );
}

// Comprueba el puerto antes de arrancar, para fallar con un mensaje claro en lugar
// de que Angular ofrezca uno aleatorio.
function puertoLibre(p) {
  return new Promise((ok) => {
    const s = createServer()
      .once('error', () => ok(false))
      .once('listening', () => s.close(() => ok(true)))
      .listen(p, 'localhost');
  });
}

if (!(await puertoLibre(puerto))) {
  console.error(
    `El puerto ${puerto} (FRONTEND_PORT) está ocupado. Cierre el proceso que lo usa ` +
      '(p. ej. el contenedor frontend de Docker o otro ng serve) o cambie FRONTEND_PORT en el .env.',
  );
  process.exit(1);
}

const ng = spawn('npx', ['ng', 'serve', '--port', String(puerto), ...process.argv.slice(2)], {
  stdio: 'inherit',
  shell: process.platform === 'win32',
});
ng.on('exit', (codigo) => process.exit(codigo ?? 0));
for (const senal of ['SIGINT', 'SIGTERM']) process.on(senal, () => ng.kill(senal));
