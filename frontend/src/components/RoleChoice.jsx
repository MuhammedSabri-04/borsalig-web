// P-11.10 – Dört rolden birini seçme: kullanıcı ekleme formu ve "Rolü değiştir" penceresi
import { ROLES } from '../lib/roles.js';
import RadioGroup from './RadioGroup.jsx';

const OPTIONS = ROLES.map(({ value, text, note }) => ({ value, text, note, testid: `role-option-${value}` }));

// form.field('role') doğrudan verilebilir.
export default function RoleChoice(field) {
  return <RadioGroup legend="Rol" options={OPTIONS} errorTestid="user-form-role-error" {...field} />;
}
