// P-11.10 – Kullanıcı: bilgileri, rolünü değiştirme, pasifleştirme ve silme (FR-USR-02, 04, 05, 06, 07)
import { useRef, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router';
import { changeUserRole, deleteUser, getUser, setUserActive } from '../api/admin.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Badge from '../components/Badge.jsx';
import Button from '../components/Button.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import DetailHeader from '../components/DetailHeader.jsx';
import ErrorView from '../components/ErrorView.jsx';
import Facts, { Fact } from '../components/Facts.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RoleChoice from '../components/RoleChoice.jsx';
import { formatDateTime } from '../lib/format.js';
import { label } from '../lib/labels.js';
import { useApi } from '../lib/useApi.js';
import { usePageTitle } from '../lib/usePageTitle.js';
import './UserPage.css';

export default function UserPage() {
  const { id } = useParams();
  const user = useApi(() => getUser(id), [id]);

  // 400: adresteki id sayı değil
  if ([400, 404].includes(user.error?.status)) return <UserNotFound />;
  if (user.loading) return <Loading rows={6} />;
  if (!user.data) return <ErrorView error={user.error} onRetry={user.reload} />;

  return <UserDetail key={user.data.id} user={user.data} onChange={user.reload} />;
}

function UserNotFound() {
  return (
    <div data-testid="user-not-found">
      <PageHeader title="Kullanıcı bulunamadı" />
      <Link className="button button-primary" to="/yonetim/kullanicilar" data-testid="back-to-users">
        Kullanıcılara dön
      </Link>
    </div>
  );
}

function UserDetail({ user, onChange }) {
  usePageTitle(user.displayName);
  const auth = useAuth();
  const from = useLocation().state?.from ?? ''; // listeden gelindiyse süzgeçleri ve sayfası

  return (
    <>
      <DetailHeader back={{ to: `/yonetim/kullanicilar${from}`, text: 'Kullanıcılar', testid: 'back-to-users' }}>
        <div className="detail-name user-heading">
          <h1 data-testid="user-name">{user.displayName}</h1>
          <p data-testid="user-email">{user.email}</p>
        </div>
      </DetailHeader>
      <Facts>
        <Fact name="Durum" testid="user-status">
          {user.active ? 'Aktif' : <Badge tone="red">Pasif</Badge>}
        </Fact>
        <Fact name="Rol" testid="user-role">
          {label('role', user.role)}
        </Fact>
        <Fact name="Kayıt" testid="user-created-at">
          {formatDateTime(user.createdAt)}
        </Fact>
      </Facts>
      {user.id === auth.user.id ? <OwnAccount /> : <Actions user={user} from={from} onChange={onChange} />}
    </>
  );
}

function OwnAccount() {
  return (
    <div className="user-own" data-testid="user-own-note">
      <p>Bu senin hesabın. Rolünü ve durumunu ancak başka bir Admin değiştirebilir.</p>
      <Link className="text-link" to="/profil" data-testid="user-own-profile">
        Adını ve şifreni değiştir
      </Link>
    </div>
  );
}

// Düğmeyi gizlemek sadece görünüştür. Kendi hesabını ve son aktif Admin'i backend korur (FR-USR-06).
function Actions({ user, from, onChange }) {
  const { can } = useAuth();
  const navigate = useNavigate();
  const [question, setQuestion] = useState(null); // açık olan pencere: 'role', 'active' ya da 'delete'
  const section = useRef(null);
  const canUpdate = can('USER_UPDATE');
  const canDelete = can('USER_DELETE');
  const close = () => setQuestion(null);

  // Hata olsa da kullanıcı yeniden okunur: bu arada başka bir Admin değiştirmiş ya da silmiş olabilir.
  async function change(action) {
    try {
      await action();
    } finally {
      await onChange();
    }
  }

  async function remove() {
    await deleteUser(user.id);
    navigate(`/yonetim/kullanicilar${from}`, { replace: true }); // geri tuşu silinen kullanıcıya dönmesin
  }

  // Yetki, pencere açıkken geri alınabilir. O zaman düğmeler kalkar, pencere nedenini yazarak açık kalır.
  return (
    <div className="user-actions" ref={section} tabIndex={-1}>
      {canUpdate && (
        <Button variant="secondary" data-testid="user-change-role" onClick={() => setQuestion('role')}>
          Rolü değiştir
        </Button>
      )}
      {canUpdate && (
        <Button
          variant="secondary"
          data-testid={user.active ? 'user-deactivate' : 'user-activate'}
          onClick={() => setQuestion('active')}
        >
          {user.active ? 'Pasifleştir' : 'Aktifleştir'}
        </Button>
      )}
      {canDelete && (
        <Button variant="danger" data-testid="user-delete" onClick={() => setQuestion('delete')}>
          Kullanıcıyı sil
        </Button>
      )}

      {question === 'role' && (
        <RoleDialog
          user={user}
          onConfirm={(role) => change(() => changeUserRole(user.id, role))}
          onClose={close}
          fallbackFocus={section}
        />
      )}
      {question === 'active' && (
        <ActiveDialog
          user={user}
          onConfirm={(active) => change(() => setUserActive(user.id, active))}
          onClose={close}
          fallbackFocus={section}
        />
      )}
      {question === 'delete' && (
        <ConfirmDialog
          title="Kullanıcı silinsin mi?"
          confirmText="Kullanıcıyı sil"
          doneText="Kullanıcı silindi"
          onConfirm={remove}
          onClose={close}
          fallbackFocus={section}
        >
          <p>
            {user.displayName} portföyü, takip listeleri ve alarmlarıyla birlikte silinir. Geri alınamaz. Emri, lig
            üyeliği veya duyurusu olan kullanıcı silinemez.
          </p>
        </ConfirmDialog>
      )}
    </div>
  );
}

function RoleDialog({ user, onConfirm, onClose, fallbackFocus }) {
  const [role, setRole] = useState(user.role);

  return (
    <ConfirmDialog
      title="Rolü değiştir"
      confirmText="Rolü değiştir"
      variant="primary"
      disabled={role === user.role}
      doneText="Rol değiştirildi"
      onConfirm={() => onConfirm(role)}
      onClose={onClose}
      fallbackFocus={fallbackFocus}
    >
      <p>{user.displayName} yeni rolünü hemen kullanır, yeniden giriş yapması gerekmez.</p>
      <RoleChoice name="role" value={role} onChange={(event) => setRole(event.target.value)} />
    </ConfirmDialog>
  );
}

// Pencere açıkken kullanıcı yeniden okunur ve active değişir. Metin açıldığı andaki soruda kalır.
function ActiveDialog({ user, onConfirm, onClose, fallbackFocus }) {
  const [active] = useState(user.active);

  return (
    <ConfirmDialog
      title={active ? 'Kullanıcı pasifleştirilsin mi?' : 'Kullanıcı aktifleştirilsin mi?'}
      confirmText={active ? 'Pasifleştir' : 'Aktifleştir'}
      variant={active ? 'danger' : 'primary'}
      doneText={active ? 'Kullanıcı pasifleştirildi' : 'Kullanıcı aktifleştirildi'}
      onConfirm={() => onConfirm(!active)}
      onClose={onClose}
      fallbackFocus={fallbackFocus}
    >
      <p>
        {active
          ? `${user.displayName} oturumdan çıkarılır ve giriş yapamaz. Hiçbir kaydı silinmez, sonra yeniden aktifleştirebilirsin.`
          : `${user.displayName} şifresiyle yeniden giriş yapabilir.`}
      </p>
    </ConfirmDialog>
  );
}
