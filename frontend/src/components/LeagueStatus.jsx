// P-11.8 – Ligin durum rozeti, süren ligden ayrılanda yanında "Ayrıldın"
import { label } from '../lib/labels.js';
import Badge from './Badge.jsx';

const TONES = { PENDING: 'yellow', ACTIVE: 'green' };

export default function LeagueStatus({ league: { status, leftAt }, ...rest }) {
  return (
    <span className="league-status" {...rest}>
      <Badge tone={TONES[status]}>{label('leagueStatus', status)}</Badge> {leftAt && <Badge>Ayrıldın</Badge>}
    </span>
  );
}
