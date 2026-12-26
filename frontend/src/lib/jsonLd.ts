import type { Office } from './api/client';

// WHY: a "</script>" inside a value would end the script element early, so "<" is escaped as a JSON unicode escape.
export function serializeJsonLd(data: object): string {
  return JSON.stringify(data).replace(/</g, '\\u003c');
}

function schemaDayName(day: Office['openingPeriods'][number]['days'][number]): string {
  return day.charAt(0) + day.slice(1).toLowerCase();
}

export function officeGeoAndHours({
  latitude,
  longitude,
  openingPeriods,
}: Pick<Office, 'latitude' | 'longitude' | 'openingPeriods'>): object {
  return {
    ...(latitude !== null && longitude !== null
      ? { geo: { '@type': 'GeoCoordinates', latitude, longitude } }
      : {}),
    ...(openingPeriods.length > 0
      ? {
          openingHoursSpecification: openingPeriods.map(({ days, opens, closes }) => ({
            '@type': 'OpeningHoursSpecification',
            dayOfWeek: days.map(schemaDayName),
            opens,
            closes,
          })),
        }
      : {}),
  };
}
