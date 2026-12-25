// P-11.10 – Kullanıcılar: arama, rol süzgeci ve liste (FR-USR-01)
import { Link, useLocation } from 'react-router';
import { getUsers } from '../api/admin.js';
import Badge from '../components/Badge.jsx';
import Button from '../components/Button.jsx';
import Can from '../components/Can.jsx';
import DataTable from '../components/DataTable.jsx';
import EmptyState from '../components/EmptyState.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import SearchField from '../components/SearchField.jsx';
import Select from '../components/Select.jsx';
import { formatDateTime, formatQuantity } from '../lib/format.js';
import { label } from '../lib/labels.js';
import { ROLES } from '../lib/roles.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import './UsersPage.css';

const PAGE_SIZE = 20;

const ROLE_OPTIONS = [{ value: '', text: 'Tüm roller' }, ...ROLES];

export default function UsersPage() {
  const { params, page, changeFilter, setFilters, goToPage } = useListParams();
  const { search } = useLocation();
  const q = params.get('q') ?? '';
  const role = ROLES.find(({ value }) => value === params.get('role'))?.value;

  const users = useApi(
    () => getUsers({ q, role, page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [q, role, page],
    { interval: 60_000, keepPrevious: true },
  );

  return (
    <>
      <PageHeader title="Kullanıcılar">
        <Can permission="USER_CREATE">
          <Link
            className="button button-primary"
            to="/yonetim/kullanicilar/yeni"
            state={{ canGoBack: true }}
            data-testid="user-create"
          >
            Kullanıcı ekle
          </Link>
        </Can>
      </PageHeader>
      <div className="users-bar">
        <SearchField
          label="Ad veya e-posta ara"
          value={q}
          onSearch={(text) => changeFilter('q', text, { replace: true })}
          data-testid="users-search"
        />
        <Select
          label="Rol"
          options={ROLE_OPTIONS}
          value={role ?? ''}
          onChange={(event) => changeFilter('role', event.target.value)}
          data-testid="users-role-filter"
        />
        <p role="status" data-testid="users-count">
          {users.data && `${formatQuantity(users.data.totalElements)} kullanıcı`}
        </p>
      </div>
      <PagedList
        list={users}
        noun="kullanıcı"
        empty={
          <EmptyState title="Aramana uyan kullanıcı yok">
            <Button data-testid="clear-filters" onClick={() => setFilters({})}>
              Süzgeçleri temizle
            </Button>
          </EmptyState>
        }
        refreshError="Liste yenilenemiyor. Son okunan hâlini görüyorsun."
        loadingRows={PAGE_SIZE * 2} // dar ekranda satırlar yüksektir
        onPageChange={goToPage}
      >
        {(rows) => (
          <DataTable
            name="users"
            label="Kullanıcılar"
            columns={columnsFor(search)}
            rows={rows}
            rowTestid={({ id }) => `user-row-${id}`}
            stale={users.stale}
          />
        )}
      </PagedList>
    </>
  );
}

// from: kullanıcının sayfasındaki "Kullanıcılar" bağlantısı aynı süzgeçlere geri döner.
function columnsFor(from) {
  return [
    {
      name: 'name',
      title: 'Ad',
      cell: ({ id, displayName }) => (
        <Link
          className="row-link"
          to={`/yonetim/kullanicilar/${id}`}
          state={{ from }}
          data-testid={`user-link-${id}`}
        >
          {displayName}
        </Link>
      ),
    },
    { name: 'email', title: 'E-posta', cell: ({ email }) => email },
    { name: 'role', title: 'Rol', cell: ({ role }) => label('role', role) },
    {
      name: 'status',
      title: 'Durum',
      // Dar ekranda sadece "Pasif" yazar, aktif olan zaten olağan hâldir.
      cell: ({ active }) => (active ? <span className="users-active">Aktif</span> : <Badge tone="red">Pasif</Badge>),
    },
    {
      name: 'created',
      title: 'Kayıt',
      number: true,
      cell: ({ createdAt }) => (
        <>
          <span className="cell-label">Kayıt </span>
          {formatDateTime(createdAt)}
        </>
      ),
    },
  ];
}
