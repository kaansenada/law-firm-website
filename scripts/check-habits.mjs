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
      // WHY: any year and month on its own in these files is a notice version, wherever the example sits.
      ['contracts/contact-service.yaml', /(?<![-\d])(\d{4}-\d{2})(?![-\d])/],
      ['contracts/public-bff.yaml', /(?<![-\d])(\d{4}-\d{2})(?![-\d])/],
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
    name: 'inbox page size',
    copies: [
      ['services/contact-service/src/main/java/tr/av/lawfirm/contactservice/contact/ContactRequestService.java', /PAGE_SIZE = (\d+);/],
      ['apps/staff-bff/src/main/java/tr/av/lawfirm/staffbff/message/MessagePage.java', /PAGE_SIZE = (\d+);/],
      ['contracts/contact-service.yaml', /maxItems: (\d+)/],
      ['contracts/contact-service.yaml', /(\d+) rows per page/],
      ['contracts/staff-bff.yaml', /maxItems: (\d+)/],
      ['contracts/staff-bff.yaml', /(\d+) rows per page/],
    ],
  },
  {
    name: 'staff site port',
    copies: [
      ['apps/staff-web/vite.config.ts', /const PORT = (\d+);/],
      ['.claude/launch.json', /"staff-web",[^}]*"port": (\d+)/],
      ['apps/staff-web/README.md', /http:\/\/localhost:(43\d\d)/],
    ],
  },
  {
    name: 'staff BFF port',
    copies: [
      ['apps/staff-bff/src/main/resources/application.yml', /^  port: (\d+)$/m],
      ['apps/staff-web/vite.config.ts', /'\/api': 'http:\/\/localhost:(\d+)'/],
      ['apps/staff-web/README.md', /http:\/\/localhost:(80\d\d)/],
      ['infra/compose/compose.yaml', /127\.0\.0\.1:(8081):/],
    ],
  },
  {
    name: 'highest inbox page number',
    copies: [
      ['apps/staff-web/src/lib/inboxAddress.ts', /HIGHEST_PAGE = (\d+);/],
      ['contracts/staff-bff.yaml', /maximum: (\d+), default: 1 /],
      ['contracts/contact-service.yaml', /maximum: (\d+), default: 1 /],
      ['apps/staff-bff/src/main/java/tr/av/lawfirm/staffbff/message/ListQuery.java', /@Max\(([\d_]+)\) Integer page/],
      ['services/contact-service/src/main/java/tr/av/lawfirm/contactservice/contact/ContactRequestController.java', /@Max\(([\d_]+)\) int page/],
    ],
  },
  {
    name: 'default login attempts',
    copies: [
      ['apps/staff-bff/src/main/resources/application.yml', /STAFF_LOGIN_RATE_LIMIT:(\d+)\/\d+m\}/],
      ['infra/compose/.env.example', /^STAFF_LOGIN_RATE_LIMIT=(\d+)\/\d+m$/m],
      ['contracts/staff-bff.yaml', /At most (\d+) attempts per/],
      ['README.md', /`STAFF_LOGIN_RATE_LIMIT` \(`(\d+)\/\d+m`\)/],
    ],
  },
  {
    name: 'default login limit minutes',
    copies: [
      ['apps/staff-bff/src/main/resources/application.yml', /STAFF_LOGIN_RATE_LIMIT:\d+\/(\d+)m\}/],
      ['infra/compose/.env.example', /^STAFF_LOGIN_RATE_LIMIT=\d+\/(\d+)m$/m],
      ['contracts/staff-bff.yaml', /attempts per (\d+) minutes/],
      ['README.md', /`STAFF_LOGIN_RATE_LIMIT` \(`\d+\/(\d+)m`\)/],
    ],
  },
  {
    name: 'request body limit in KiB',
    copies: [
      ['libs/web-support/src/main/java/tr/av/lawfirm/websupport/RequestSizeLimitFilter.java', /MAX_BODY_BYTES = (\d+) \* 1024;/],
      ['contracts/public-bff.yaml', /over (\d+) KiB/],
      ['contracts/staff-bff.yaml', /over (\d+) KiB/],
      ['contracts/contact-service.yaml', /over (\d+) KiB/],
    ],
  },
  {
    name: 'contact name pattern',
    copies: [
      ['libs/web-support/src/main/java/tr/av/lawfirm/websupport/ContactPatterns.java', /String NAME = "(.+)";/],
      ['contracts/public-bff.yaml', /^        fullName:\n(?:          .*\n)*?          pattern: '(.+)'$/m],
      ['contracts/contact-service.yaml', /^        fullName:\n(?:          .*\n)*?          pattern: '(.+)'$/m],
    ],
  },
  {
    name: 'contact email pattern',
    copies: [
      ['libs/web-support/src/main/java/tr/av/lawfirm/websupport/ContactPatterns.java', /String EMAIL = "(.+)";/],
      ['contracts/public-bff.yaml', /^        email:\n(?:          .*\n)*?          pattern: '(.+)'$/m],
      ['contracts/contact-service.yaml', /^        email:\n(?:          .*\n)*?          pattern: '(.+)'$/m],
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

// WHY: Java writes 100_000 for the number the other files write as 100000.
const withoutDigitGroups = (value) => value.replace(/(?<=\d)_(?=\d)/g, '');
// WHY: a Java string doubles each backslash that YAML writes once.
const withoutJavaEscapes = (value) => value.replaceAll('\\\\', '\\');

for (const { name, copies } of LINKED_VALUES) {
  const found = copies.flatMap(([path, pattern]) => {
    const text = read(path);
    const matches = [...text.matchAll(new RegExp(pattern.source, `${pattern.flags}g`))];
    if (matches.length === 0) return [{ path, value: undefined }];
    return matches.map((match) => ({ path: `${path}:${text.slice(0, match.index).split('\n').length}`, value: withoutJavaEscapes(withoutDigitGroups(match[1].trim())) }));
  });
  for (const { path, value } of found) {
    if (value === undefined) problems.push(`${path}: "${name}" was not found; update LINKED_VALUES in scripts/check-habits.mjs`);
  }
  if (new Set(found.map(({ value }) => value)).size > 1) {
    problems.push(`"${name}" differs: ${found.map(({ path, value }) => `${path} = ${value}`).join(', ')}`);
  }
}

// WHY: the public BFF and the contact service validate the same fields, so their limits must not drift apart.
function contractRules(path, schema) {
  const block = read(path).match(new RegExp(`^    ${schema}:\\n((?:      .*\\n|\\n)+)`, 'm'))?.[1] ?? '';
  const rules = new Map();
  for (const [, field, body] of block.matchAll(/^        (\w+):\n((?:          .*\n)+)/gm)) {
    const limits = body.match(/^          (?:type|format|minLength|maxLength|pattern|const): .+$/gm) ?? [];
    rules.set(field, limits.map((line) => line.trim()).sort().join('; '));
  }
  rules.set('required', block.match(/^      required: (.+)$/m)?.[1]);
  return rules;
}

function javaRules(path) {
  const header = read(path).match(/public record \w+\(\n([\s\S]*?)\) \{/)?.[1] ?? '';
  const lines = header.split('\n').map((line) => line.trim().replace(/,$/, ''));
  return new Map(lines.map((line) => [line.match(/(\w+)$/)?.[1], line]));
}

const HONEYPOT = 'website';
const CONTACT_FIELDS = ['fullName', 'email', 'phone', 'message', 'privacyNoticeRead', 'privacyNoticeVersion'];
const SAME_FIELD_RULES = [
  {
    name: 'contact field limit',
    keys: [...CONTACT_FIELDS, 'required'],
    sides: [
      ['contracts/public-bff.yaml', contractRules('contracts/public-bff.yaml', 'ContactRequest')],
      ['contracts/contact-service.yaml', contractRules('contracts/contact-service.yaml', 'NewContactRequest')],
    ],
  },
  {
    name: 'contact field validation',
    keys: CONTACT_FIELDS,
    sides: [
      'apps/public-bff/src/main/java/tr/av/lawfirm/publicbff/contact/ContactRequest.java',
      'services/contact-service/src/main/java/tr/av/lawfirm/contactservice/contact/NewContactRequest.java',
    ].map((path) => [path, javaRules(path)]),
  },
];

for (const { name, keys, sides } of SAME_FIELD_RULES) {
  for (const [path, rules] of sides) {
    for (const field of keys) {
      if (!rules.get(field)) problems.push(`${path}: "${name}" of ${field} was not found; update scripts/check-habits.mjs`);
    }
  }
  const [[firstPath, first], [secondPath, second]] = sides;
  for (const field of new Set([...first.keys(), ...second.keys()])) {
    if (field !== HONEYPOT && first.get(field) !== second.get(field)) {
      problems.push(`"${name}" of ${field} differs: ${firstPath} = ${first.get(field)}, ${secondPath} = ${second.get(field)}`);
    }
  }
}

const javaModules = [...read('pom.xml').matchAll(/<module>([^<]+)<\/module>/g)].map(([, module]) => module);
if (javaModules.length === 0) problems.push('pom.xml: no <module> was found; update scripts/check-habits.mjs');

// WHY: Maven needs every module's pom to load the reactor, so the image build has to list each one.
for (const module of javaModules) {
  const needed = [
    ['infra/compose/java-app.Dockerfile', `COPY ${module}/pom.xml ${module}/pom.xml`],
    ['.dockerignore', `!${module}/pom.xml`],
    ['.dockerignore', `!${module}/src`],
  ];
  for (const [path, line] of needed) {
    if (!read(path).split('\n').includes(line)) problems.push(`${path}: the line "${line}" is missing for Java module ${module}`);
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

// WHY: every page and application has its own, because the framework asks for them by name.
const FRAMEWORK_HOOKS = new Set(['getStaticPaths', 'main']);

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
const frontendFiles = ['apps/public-web/src', 'apps/staff-web/src'].flatMap((folder) => sourceFiles(folder, /\.(ts|tsx|astro)$/));
const javaFiles = javaModules.flatMap((module) => sourceFiles(`${module}/src/main/java`, /\.java$/));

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
