export function checkedBffBaseUrl(value: string | undefined): string {
  const baseUrl = (value ?? '').trim().replace(/\/+$/, '');
  if (baseUrl !== '' && !baseUrl.endsWith('/api/v1')) {
    throw new Error(
      `PUBLIC_BFF_BASE_URL is "${baseUrl}" but must end in /api/v1, for example http://localhost:8080/api/v1 (or leave it empty).`,
    );
  }
  return baseUrl;
}
