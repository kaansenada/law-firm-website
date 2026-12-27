interface ImportMetaEnv {
  readonly PUBLIC_BFF_BASE_URL?: string;
  readonly BFF_BUILD_BASE_URL?: string;
  readonly ALLOW_MISSING_OFFICE?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
