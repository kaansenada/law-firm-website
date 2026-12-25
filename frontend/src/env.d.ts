interface ImportMetaEnv {
  readonly PUBLIC_BFF_BASE_URL?: string;
  readonly BFF_BUILD_BASE_URL?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
