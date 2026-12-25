// P-11.10 – Roller ve yetkiler: rolün 22 yetkisini açıp kapatma (FR-ROLE-01, 02, 03, 04, 05)
import { useId, useRef, useState } from 'react';
import { useBeforeUnload, useBlocker, useSearchParams } from 'react-router';
import { getPermissions, getRoles, updateRolePermissions } from '../api/admin.js';
import { ApiException } from '../api/client.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import ErrorView from '../components/ErrorView.jsx';
import FormError from '../components/FormError.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Tabs from '../components/Tabs.jsx';
import { useToast } from '../components/Toast.jsx';
import { label } from '../lib/labels.js';
import { groupPermissions } from '../lib/roles.js';
import { useApi } from '../lib/useApi.js';
import './RolesPage.css';

export default function RolesPage() {
  return (
    <>
      <PageHeader title="Roller ve yetkiler" />
      <RolesBody />
    </>
  );
}

// Roller sayfa her açıldığında okunur ama açıkken yenilenmez: işaretlenen kutular kullanıcının elinde değişmesin.
function RolesBody() {
  const roles = useApi(getRoles);
  const permissions = useApi(getPermissions);

  if (roles.loading || permissions.loading) return <Loading rows={12} />;
  const failed = [roles, permissions].find(({ error }) => error);
  if (failed) return <ErrorView error={failed.error} onRetry={failed.reload} />;
  return <Roles loaded={roles.data} permissions={permissions.data} />;
}

function Roles({ loaded, permissions }) {
  const [params, setParams] = useSearchParams();
  const [saved, setSaved] = useState({}); // bu sayfada kaydedilen roller: { 3: rol }
  const roles = loaded.map((role) => saved[role.id] ?? role);
  const role = roles.find(({ name }) => name === params.get('role')) ?? roles[0];

  return (
    <>
      <Tabs
        label="Rol"
        options={roles.map(({ name, permissions: codes }) => ({
          value: name,
          text: label('role', name),
          note: `${codes.length} yetki`,
          testid: `role-tab-${name}`,
        }))}
        value={role.name}
        // replace: geri tuşu sekmelerde değil sayfalarda gezer.
        onChange={(name) => setParams({ role: name }, { replace: true, preventScrollReset: true })}
      />
      <RolePermissions
        key={role.id}
        role={role}
        permissions={permissions}
        onSaved={(next) => setSaved((current) => ({ ...current, [next.id]: next }))}
      />
    </>
  );
}

function RolePermissions({ role, permissions, onSaved }) {
  const { user, refreshUser } = useAuth();
  const showToast = useToast();
  const [checked, setChecked] = useState(role.permissions);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const changes = permissions.filter(({ code }) => checked.includes(code) !== role.permissions.includes(code)).length;

  function toggle(code, on) {
    setChecked((current) => (on ? [...current, code] : current.filter((other) => other !== code)));
    setError(null);
  }

  async function save() {
    setBusy(true);
    setError(null);
    try {
      const next = await updateRolePermissions(role.id, checked);
      setChecked(next.permissions);
      onSaved(next);
      showToast('Yetkiler güncellendi');
      // Kendi rolün değiştiyse menü ve düğmeler de değişir (FR-ROLE-04).
      if (role.name === user.role) await refreshUser();
    } catch (failure) {
      if (!(failure instanceof ApiException)) throw failure;
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="permission-groups">
        {groupPermissions(permissions).map(({ title, items }) => (
          <PermissionGroup
            key={title}
            title={title}
            items={items}
            checked={checked}
            // Yoksa rol yönetimine kimse giremez, yetkiyi geri verecek kimse de kalmazdı (FR-ROLE-05).
            isLocked={(code) => role.name === 'ADMIN' && code === 'ROLE_MANAGE'}
            busy={busy}
            onToggle={toggle}
          />
        ))}
      </div>
      <div className="role-bar">
        <FormError message={error} testid="role-error" />
        <p role="status" data-testid="role-changes">
          {changes > 0 ? `${changes} değişiklik kaydedilmedi` : 'Değişiklik yok'}
        </p>
        <Button
          variant="secondary"
          disabled={changes === 0 || busy}
          data-testid="role-reset"
          onClick={() => {
            setChecked(role.permissions);
            setError(null);
          }}
        >
          Geri al
        </Button>
        <Button disabled={changes === 0} busy={busy} data-testid="role-save" onClick={save}>
          Kaydet
        </Button>
      </div>
      <LeaveGuard when={changes > 0} />
    </>
  );
}

function PermissionGroup({ title, items, checked, isLocked, busy, onToggle }) {
  const id = useId();

  return (
    <section role="group" aria-labelledby={id}>
      <h2 id={id}>
        {title}{' '}
        <span>
          {items.filter(({ code }) => checked.includes(code)).length} / {items.length}
        </span>
      </h2>
      {items.map(({ code, description }) => (
        <label key={code}>
          <input
            type="checkbox"
            checked={checked.includes(code)}
            disabled={isLocked(code)}
            data-testid={`permission-${code}`}
            onChange={(event) => !busy && onToggle(code, event.target.checked)}
          />
          <span>
            {description}
            <small>
              {code}
              {isLocked(code) && ', Admin bu yetkiyi kaybedemez'}
            </small>
          </span>
        </label>
      ))}
    </section>
  );
}

// Kaydedilmemiş değişiklik varken başka role ya da sayfaya geçmeden sorar.
function LeaveGuard({ when }) {
  const leaving = useRef(false);
  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) => when && addressOf(currentLocation) !== addressOf(nextLocation),
  );
  // Sekme kapatılırken ya da sayfa yenilenirken soruyu tarayıcı kendi metniyle sorar.
  useBeforeUnload((event) => when && event.preventDefault());

  if (blocker.state !== 'blocked') return null;
  return (
    <ConfirmDialog
      title="Değişiklikler kaybolacak"
      confirmText="Kaydetmeden geç"
      cancelText="Burada kal"
      onConfirm={() => {
        leaving.current = true;
      }}
      // Geçiş pencere kapandıktan sonra yapılır: tarayıcı odağı önce basılan sekmeye geri versin.
      onClose={() => (leaving.current ? blocker.proceed() : blocker.reset())}
    >
      <p>Bu rolde kaydetmediğin değişiklikler var.</p>
    </ConfirmDialog>
  );
}

const addressOf = ({ pathname, search }) => pathname + search;
