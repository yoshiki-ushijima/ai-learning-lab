import { spawnSync } from 'node:child_process';
import { existsSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

function isAsciiPath(value) {
  return [...value].every((character) => character.charCodeAt(0) <= 0x7f);
}

const repositoryRoot = resolve(fileURLToPath(new URL('..', import.meta.url)));
const typeScriptCli = join(repositoryRoot, 'node_modules', 'typescript', 'bin', 'tsc');
const viteCli = join(repositoryRoot, 'node_modules', 'vite', 'bin', 'vite.js');
const typecheck = spawnSync(
  process.execPath,
  [typeScriptCli, '--noEmit', '-p', 'frontend/tsconfig.json'],
  { cwd: repositoryRoot, stdio: 'inherit' },
);

if (typecheck.error) throw typecheck.error;
if (typecheck.status !== 0) process.exit(typecheck.status ?? 1);

if (process.platform !== 'win32' || isAsciiPath(repositoryRoot)) {
  const build = spawnSync(
    process.execPath,
    [viteCli, 'build', '--config', 'frontend/vite.config.ts'],
    {
      cwd: repositoryRoot,
      stdio: 'inherit',
    },
  );
  if (build.error) throw build.error;
  process.exit(build.status ?? 1);
}

const driveLetter = [...'ZYXWVUTSRQPONMLKJIHGFED'].find((letter) => !existsSync(`${letter}:\\`));
if (!driveLetter)
  throw new Error('No free drive letter is available for the Windows build path alias.');
const drive = `${driveLetter}:`;
const subst = spawnSync('subst.exe', [drive, repositoryRoot], {
  stdio: 'inherit',
});
if (subst.error) throw subst.error;
if (subst.status !== 0) process.exit(subst.status ?? 1);

let buildStatus;
try {
  const build = spawnSync(
    process.execPath,
    [viteCli, 'build', '--config', 'frontend/vite.config.ts'],
    { cwd: `${drive}\\`, stdio: 'inherit' },
  );
  if (build.error) throw build.error;
  buildStatus = build.status ?? 1;
} finally {
  spawnSync('subst.exe', [drive, '/d'], { stdio: 'inherit' });
}
process.exitCode = buildStatus;
