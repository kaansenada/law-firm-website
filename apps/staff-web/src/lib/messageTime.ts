// WHY: the office reads times as Turkish clock times, whatever zone the computer is set to.
const OFFICE_ZONE = 'Europe/Istanbul';

const officeTime = new Intl.DateTimeFormat('tr-TR', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  timeZone: OFFICE_ZONE,
});

const officeDate = new Intl.DateTimeFormat('en-CA', {
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  timeZone: OFFICE_ZONE,
});

const DAY_MS = 24 * 60 * 60 * 1000;

export function formatMessageTime(isoTime: string): string {
  return officeTime.format(new Date(isoTime));
}

// WHY: never negative, because this computer's clock may be behind the server's around midnight.
export function waitingDays(createdAt: string, now: Date): number {
  const day = (time: Date) => Date.parse(officeDate.format(time));
  return Math.max(0, Math.round((day(now) - day(new Date(createdAt))) / DAY_MS));
}
