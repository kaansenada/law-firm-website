// WHY: a "</script>" inside a value would end the script element early, so "<" is escaped as a JSON unicode escape.
export function serializeJsonLd(data: object): string {
  return JSON.stringify(data).replace(/</g, '\\u003c');
}
