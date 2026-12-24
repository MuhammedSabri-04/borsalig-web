// P-11.3 – İçindekini sadece yetkisi olana gösterir: <Can permission="ORDER_CREATE">…</Can>
import { useAuth } from '../auth/AuthContext.jsx';

export default function Can({ permission, children }) {
  const { can } = useAuth();

  return can(permission) ? children : null;
}
