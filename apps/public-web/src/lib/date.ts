// WHY: content dates are stored as UTC midnight, so formatting in the build machine's zone could show the day before.
const turkishDate = new Intl.DateTimeFormat('tr-TR', { dateStyle: 'long', timeZone: 'UTC' });

export function formatDate(date: Date): string {
  return turkishDate.format(date);
}

export function isoDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}
