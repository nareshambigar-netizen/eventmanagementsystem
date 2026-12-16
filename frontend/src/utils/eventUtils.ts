export function downloadCalendarInvite(event: {
  eventName?: string;
  description?: string;
  venue?: string;
  eventDate?: string;
  startTime?: string;
  endTime?: string;
}) {
  const title = event.eventName || 'EventSphere Event';
  const datePart = (event.eventDate || new Date().toISOString().slice(0, 10)).replace(/-/g, '');
  const startPart = (event.startTime || '09:00:00').replace(/:/g, '').padEnd(6, '0').slice(0, 6);
  const endPart = (event.endTime || '12:00:00').replace(/:/g, '').padEnd(6, '0').slice(0, 6);
  const dtStart = `${datePart}T${startPart}`;
  const dtEnd = `${datePart}T${endPart}`;
  const esc = (v = '') => v.replace(/\\/g, '\\\\').replace(/\n/g, '\\n').replace(/,/g, '\\,').replace(/;/g, '\\;');
  const ics = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//EventSphere//Campus Events//EN',
    'BEGIN:VEVENT',
    `UID:eventsphere-${datePart}-${Date.now()}@eventsphere.local`,
    `DTSTAMP:${new Date().toISOString().replace(/[-:]/g, '').replace(/\.\d+Z$/, 'Z')}`,
    `DTSTART:${dtStart}`,
    `DTEND:${dtEnd}`,
    `SUMMARY:${esc(title)}`,
    `LOCATION:${esc(event.venue || 'Campus Venue')}`,
    `DESCRIPTION:${esc(event.description || 'Registered via EventSphere')}`,
    'END:VEVENT',
    'END:VCALENDAR',
  ].join('\r\n');

  const blob = new Blob([ics], { type: 'text/calendar;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = `${title.toLowerCase().replace(/[^a-z0-9]+/g, '-')}.ics`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function downloadCsv(filename: string, headers: string[], rows: Array<Array<unknown>>) {
  const escapeCell = (value: unknown) => {
    const str = value === null || value === undefined ? '' : String(value);
    return `"${str.replace(/"/g, '""')}"`;
  };
  const csv = [headers.map(escapeCell).join(','), ...rows.map((r) => r.map(escapeCell).join(','))].join('\r\n');
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export function toLocalDateTimeInput(date: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function defaultRegStart(): string {
  return toLocalDateTimeInput(new Date());
}

export function defaultRegEnd(eventDate?: string): string {
  if (eventDate) return `${eventDate}T23:59`;
  const nextWeek = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);
  return toLocalDateTimeInput(nextWeek);
}

export function getRegistrationStatusInfo(event: {
  registrationStart?: string;
  registrationEnd?: string;
  eventStatus?: string;
}): { state: 'ONGOING' | 'UPCOMING' | 'CLOSED'; label: string; detail: string } {
  const now = Date.now();
  const startMs = event.registrationStart ? new Date(event.registrationStart).getTime() : NaN;
  const endMs = event.registrationEnd ? new Date(event.registrationEnd).getTime() : NaN;

  const fmt = (ms: number) =>
    new Date(ms).toLocaleString(undefined, {
      month: 'short',
      day: 'numeric',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });

  if (event.eventStatus && ['CANCELLED', 'COMPLETED'].includes(event.eventStatus.toUpperCase())) {
    return { state: 'CLOSED', label: 'Registration Closed', detail: `Event ${event.eventStatus.toLowerCase()}` };
  }
  if (!Number.isNaN(startMs) && now < startMs) {
    return { state: 'UPCOMING', label: 'Registration Upcoming', detail: `Opens ${fmt(startMs)}` };
  }
  if (!Number.isNaN(endMs) && now > endMs) {
    return { state: 'CLOSED', label: 'Registration Closed', detail: `Closed ${fmt(endMs)}` };
  }
  if (!Number.isNaN(endMs)) {
    return { state: 'ONGOING', label: 'Registration Ongoing', detail: `Closes ${fmt(endMs)}` };
  }
  return { state: 'ONGOING', label: 'Registration Ongoing', detail: 'Open now' };
}
