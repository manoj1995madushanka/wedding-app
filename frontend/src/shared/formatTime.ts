/** Swedish writes 2026-12-30 10:00, which everybody can read. Chrome has no month names in Sinhala. */
const format = new Intl.DateTimeFormat('sv-SE', { dateStyle: 'short', timeStyle: 'short', timeZone: 'Asia/Colombo' })

/** Shows a moment from the backend in Sri Lankan time. */
export function formatTime(moment: string) {
  return format.format(new Date(moment))
}
