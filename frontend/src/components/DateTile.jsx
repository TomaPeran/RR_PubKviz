const MONTHS = ['sij', 'velj', 'ožu', 'tra', 'svi', 'lip', 'srp', 'kol', 'ruj', 'lis', 'stu', 'pro']

/** Mala "kalendarska" pločica s danom i mjesecom, npr. 23 / PRO. */
export default function DateTile({ iso }) {
  const d = new Date(iso)
  return (
    <span className="date-tile" aria-hidden="true">
      <b>{d.getDate()}</b>
      <span>{MONTHS[d.getMonth()]}</span>
    </span>
  )
}

/** Vrijeme početka, npr. "20:00", u lokalnoj zoni preglednika. */
export const formatTime = (iso) =>
  new Date(iso).toLocaleTimeString('hr-HR', { hour: '2-digit', minute: '2-digit' })
