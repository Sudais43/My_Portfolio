import { cp, readdir, readFile, rm, writeFile } from 'node:fs/promises';

const exportOrigin = 'https://portfolio.example.invalid';
const host = process.env.VERCEL_PROJECT_PRODUCTION_URL;
const origin = process.env.PORTFOLIO_BASE_URL || (host ? `https://${host}` : exportOrigin);
const url = new URL(origin);
if (url.protocol !== 'https:' || url.origin !== origin) {
  throw new Error('PORTFOLIO_BASE_URL must be an HTTPS origin without a trailing slash.');
}

const output = new URL('../dist/', import.meta.url);
await rm(output, { recursive: true, force: true });
await cp(new URL('../src/main/resources/static/', import.meta.url), output, { recursive: true });
await cp(new URL('../static-pages/', import.meta.url), output, { recursive: true });

for (const entry of await readdir(output, { recursive: true, withFileTypes: true })) {
  if (entry.isFile() && /\.(html|xml|txt)$/.test(entry.name)) {
    const file = `${entry.parentPath}/${entry.name}`;
    const content = await readFile(file, 'utf8');
    if (content.includes(exportOrigin)) {
      await writeFile(file, content.replaceAll(exportOrigin, origin));
    }
  }
}
