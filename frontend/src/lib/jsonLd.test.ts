import { describe, expect, it } from 'vitest';
import { officeGeoAndHours, serializeJsonLd } from './jsonLd';

describe('serializeJsonLd', () => {
  it('cannot close the script element early and still parses to the same value', () => {
    const data = { headline: 'Kira </script><script>alert(1)</script> artışı' };
    const json = serializeJsonLd(data);
    expect(json).not.toContain('<');
    expect(json).toContain('\\u003c/script>');
    expect(JSON.parse(json)).toEqual(data);
  });
});

describe('officeGeoAndHours', () => {
  it('maps the coordinates and opening periods to schema.org', () => {
    expect(
      officeGeoAndHours({
        latitude: 38.42,
        longitude: 27.14,
        openingPeriods: [
          { days: ['MONDAY', 'TUESDAY'], opens: '09:00', closes: '18:00' },
          { days: ['SATURDAY'], opens: '10:00', closes: '13:00' },
        ],
      }),
    ).toEqual({
      geo: { '@type': 'GeoCoordinates', latitude: 38.42, longitude: 27.14 },
      openingHoursSpecification: [
        { '@type': 'OpeningHoursSpecification', dayOfWeek: ['Monday', 'Tuesday'], opens: '09:00', closes: '18:00' },
        { '@type': 'OpeningHoursSpecification', dayOfWeek: ['Saturday'], opens: '10:00', closes: '13:00' },
      ],
    });
  });

  it('adds nothing when neither coordinates nor hours are configured', () => {
    expect(officeGeoAndHours({ latitude: null, longitude: null, openingPeriods: [] })).toEqual({});
  });

  it('keeps a coordinate of 0', () => {
    expect(officeGeoAndHours({ latitude: 0, longitude: 0, openingPeriods: [] })).toEqual({
      geo: { '@type': 'GeoCoordinates', latitude: 0, longitude: 0 },
    });
  });
});
