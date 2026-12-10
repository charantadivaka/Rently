import { build } from 'esbuild';
import { readdirSync, rmSync, mkdirSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { spawnSync } from 'node:child_process';

const root = resolve(process.cwd());
const srcApp = join(root, 'src', 'app');
const outDir = join(root, '.tmp-test-dist');

function findSpecs(dir) {
  const results = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const full = join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...findSpecs(full));
    } else if (entry.name.endsWith('.spec.ts')) {
      results.push(full);
    }
  }
  return results;
}

const specs = findSpecs(srcApp);
if (specs.length === 0) {
  console.error('No .spec.ts files found under src/app');
  process.exit(1);
}

rmSync(outDir, { recursive: true, force: true });
mkdirSync(outDir, { recursive: true });

try {
  await build({
    entryPoints: specs,
    outdir: outDir,
    bundle: true,
    platform: 'node',
    format: 'cjs',
    target: 'node20',
    sourcemap: 'inline',
    logLevel: 'silent'
  });

  const compiledFiles = [];
  function collectJs(dir) {
    for (const entry of readdirSync(dir, { withFileTypes: true })) {
      const full = join(dir, entry.name);
      if (entry.isDirectory()) collectJs(full);
      else if (entry.name.endsWith('.js')) compiledFiles.push(full);
    }
  }
  collectJs(outDir);

  const result = spawnSync(process.execPath, ['--test', ...compiledFiles], {
    stdio: 'inherit'
  });
  process.exitCode = result.status ?? 1;
} finally {
  rmSync(outDir, { recursive: true, force: true });
}
