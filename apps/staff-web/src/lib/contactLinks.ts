const ONE_PLAIN_ADDRESS = /^[^\s,;@]+@[^\s,;@]+$/;

// WHY: a mail program may split a decoded "," or ";" into more recipients, so such a value gets no link at all.
export function mailtoHref(email: string): string | null {
  const [local, domain] = email.split('@');
  if (!ONE_PLAIN_ADDRESS.test(email) || !local || !domain) return null;
  return `mailto:${encodeURIComponent(local)}@${encodeURIComponent(domain)}`;
}
