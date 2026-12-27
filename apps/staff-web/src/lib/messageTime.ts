// WHY: the office reads times as Turkish clock times, whatever zone the computer is set to.
const officeTime = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  timeZone: 'Europe/Istanbul',
});

export function formatMessageTime(isoTime: string): string {
  return officeTime.format(new Date(isoTime));
}
