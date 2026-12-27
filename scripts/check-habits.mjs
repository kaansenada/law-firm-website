import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
const read = (path) => readFileSync(join(root, path), 'utf8').replace(/\r\n/g, '\n');
const problems = [];

// WHY: a value that must live in several files is allowed only when it is listed here, so the copies cannot drift apart.
const LINKED_VALUES = [
  {
    name: 'privacy notice version',
    copies: [
      ['apps/public-web/src/lib/kvkk/notice.ts', /PRIVACY_NOTICE_VERSION = '([^']+)'/],
      ['services/contact-service/src/main/resources/application.yml', /PRIVACY_NOTICE_CURRENT_VERSION:([^}]+)\}/],
      ['infra/compose/.env.example', /^PRIVACY_NOTICE_CURRENT_VERSION=(.+)$/m],
      ['infra/compose/compose.yaml', /PRIVACY_NOTICE_CURRENT_VERSION:-([^}]+)\}/],
      ['contracts/contact-service.yaml', /privacyNoticeVersion: "([^"]+)"/],
      ['contracts/public-bff.yaml', /privacyNoticeVersion: "([^"]+)"/],
    ],
  },
  {
    name: 'contact retention days',
    copies: [
      ['apps/public-web/src/lib/kvkk/notice.ts', /CONTACT_RETENTION_DAYS = (\d+)/],
      ['services/contact-service/src/main/resources/application.yml', /CONTACT_RETENTION_DAYS:(\d+)\}/],
      ['infra/compose/compose.yaml', /CONTACT_RETENTION_DAYS:-(\d+)\}/],
      ['infra/compose/.env.example', /^CONTACT_RETENTION_DAYS=(\d+)$/m],
    ],
  },
  {
    name: 'MongoDB database name',
    copies: [
      ['infra/compose/mongo-init/init.js', /DB_NAME = '([^']+)'/],
      ['infra/compose/.env.example', /^MONGODB_URI=mongodb:\/\/[^/]+\/(\w+)/m],
      ['services/contact-service/src/main/resources/application.yml', /MONGODB_URI:mongodb:\/\/[^/]+\/(\w+)\}/],
    ],
  },
];

for (const { name, copies } of LINKED_VALUES) {
  const found = copies.map(([path, pattern]) => ({ path, value: read(path).match(pattern)?.[1].trim() }));
  for (const { path, value } of found) {
    if (value === undefined) problems.push(`${path}: "${name}" was not found; update LINKED_VALUES in scripts/check-habits.mjs`);
  }
  if (new Set(found.map(({ value }) => value)).size > 1) {
    problems.push(`"${name}" differs: ${found.map(({ path, value }) => `${path} = ${value}`).join(', ')}`);
  }
}

// WHY: Checkstyle covers Java; this is the same rule for the frontend, which has no other linter.
function checkCatchBlocks(path) {
  const lines = read(path).split('\n');
  lines.forEach((line, index) => {
    if (!/\bcatch\s*(\([^)]*\)\s*)?\{|\.catch\(/.test(line)) return;
    const nearby = lines.slice(Math.max(0, index - 1), index + 3).join('\n');
    if (!/WHY:|\bthrow\b/.test(nearby)) {
      problems.push(`${path}:${index + 1}: this catch hides a failure; rethrow it, or say why it is safe in a WHY comment next to it`);
    }
  });
}

function sourceFiles(folder, pattern) {
  return readdirSync(join(root, folder), { recursive: true })
    .map((entry) => `${folder}/${entry.replaceAll('\\', '/')}`)
    .filter((path) => pattern.test(path) && !/\.test\.tsx?$|schema\.d\.ts$/.test(path));
}

const FRAMEWORK_HOOKS = new Set(['getStaticPaths']);

// WHY: token-based clone detectors miss three-line helpers, which are what gets copied in this project.
function checkCopiedHelpers(paths, helperPattern) {
  const owners = new Map();
  for (const path of paths) {
    for (const [, ...names] of read(path).matchAll(helperPattern)) {
      const name = names.find(Boolean);
      if (FRAMEWORK_HOOKS.has(name)) continue;
      owners.set(name, new Set([...(owners.get(name) ?? []), path]));
    }
  }
  for (const [name, files] of owners) {
    if (files.size > 1) problems.push(`helper "${name}" is written in ${files.size} files; share one: ${[...files].join(', ')}`);
  }
}

const MAX_FRONTEND_FILE_LINES = 300;
const frontendFiles = sourceFiles('apps/public-web/src', /\.(ts|tsx|astro)$/);
const javaFiles = sourceFiles('apps/public-bff/src/main/java', /\.java$/);

for (const path of frontendFiles) {
  checkCatchBlocks(path);
  const lineCount = read(path).split('\n').length;
  if (lineCount > MAX_FRONTEND_FILE_LINES) {
    problems.push(`${path}: ${lineCount} lines (limit ${MAX_FRONTEND_FILE_LINES}); move repeated markup or logic into its own file`);
  }
}
checkCopiedHelpers(frontendFiles, /^(?:export )?(?:async )?function (\w+)|^(?:export )?const ([A-Z][A-Z_]+) =/gm);
checkCopiedHelpers(javaFiles, /\bstatic [\w<>.]+ (\w+)\(\w[^)]*\)\s*\{/g);

if (problems.length > 0) {
  console.error(problems.map((problem) => `- ${problem}`).join('\n'));
  process.exit(1);
}
console.log('check-habits: no problems');
