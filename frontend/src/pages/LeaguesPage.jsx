// P-11.8 – Ligler: kullanıcının ligleri, bütün ligler ve koduyla katılma (FR-LGE-03, 10, 20)
import { useState } from 'react';
import { Link, useLocation } from 'react-router';
import { getLeagues } from '../api/leagues.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import Can from '../components/Can.jsx';
import DataTable from '../components/DataTable.jsx';
import EmptyState from '../components/EmptyState.jsx';
import JoinLeagueDialog from '../components/JoinLeagueDialog.jsx';
import LeagueStatus from '../components/LeagueStatus.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatDate, formatMoney, formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import './LeaguesPage.css';

const PAGE_SIZE = 20;

const TABS = [
  { value: 'mine', text: 'Liglerim', testid: 'leagues-tab-mine' },
  { value: 'all', text: 'Tüm ligler', testid: 'leagues-tab-all' },
];

export default function LeaguesPage() {
  const { can } = useAuth();
  const { params, setFilters } = useListParams();
  const [joining, setJoining] = useState(false);
  // Lige katılamayan rolün kendi ligi olmaz, ona bütün ligler listelenir.
  const scope = can('LEAGUE_JOIN') && params.get('tab') !== 'all' ? 'mine' : 'all';

  return (
    <>
      <PageHeader title="Ligler">
        <div className="leagues-actions">
          <Can permission="LEAGUE_JOIN">
            <Button variant="secondary" data-testid="league-join" onClick={() => setJoining(true)}>
              Koduyla katıl
            </Button>
          </Can>
          <Can permission="LEAGUE_CREATE">
            <Link
              className="button button-primary"
              to="/ligler/yeni"
              state={{ canGoBack: true }}
              data-testid="league-create"
            >
              Lig oluştur
            </Link>
          </Can>
        </div>
      </PageHeader>
      <Can permission="LEAGUE_JOIN">
        <Tabs
          label="Liste"
          options={TABS}
          value={scope}
          onChange={(next) => setFilters(next === 'all' ? { tab: next } : {})}
        />
      </Can>
      <LeagueList key={scope} scope={scope} />
      {joining && <JoinLeagueDialog onClose={() => setJoining(false)} />}
    </>
  );
}

function LeagueList({ scope }) {
  const { page, goToPage } = useListParams();
  const { search } = useLocation();
  // Üye sayısı ve durum sayfa açıkken değişebilir.
  const leagues = useApi(
    () => getLeagues({ scope, page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [scope, page],
    { interval: 60_000, keepPrevious: true },
  );

  return (
    <PagedList
      list={leagues}
      noun="lig"
      empty={scope === 'mine' ? <NoLeagues /> : <EmptyState title="Henüz lig yok" />}
      refreshError="Liste yenilenemiyor. Son okunan hâlini görüyorsun."
      loadingRows={PAGE_SIZE * 2} // dar ekranda satırlar yüksektir
      onPageChange={goToPage}
    >
      {(rows) => (
        <DataTable
          name="leagues"
          label={scope === 'mine' ? 'Liglerim' : 'Tüm ligler'}
          columns={columnsFor(search)}
          rows={rows}
          rowTestid={(league) => `league-row-${league.id}`}
          stale={leagues.stale}
        />
      )}
    </PagedList>
  );
}

function NoLeagues() {
  return (
    <EmptyState title="Henüz bir ligde değilsin">
      <p>Arkadaşının davet koduyla başlamamış bir lige katılabilirsin.</p>
    </EmptyState>
  );
}

// from: lig sayfasındaki "Ligler" bağlantısı aynı sekmeye ve sayfaya geri döner.
function columnsFor(from) {
  return [
    {
      name: 'name',
      title: 'Lig',
      cell: ({ id, name }) => (
        <Link className="row-link" to={`/ligler/${id}`} state={{ from }} data-testid={`league-link-${id}`}>
          {name}
        </Link>
      ),
    },
    { name: 'status', title: 'Durum', cell: (league) => <LeagueStatus league={league} /> },
    {
      name: 'dates',
      title: 'Tarih',
      cell: ({ startAt, endAt }) => `${formatDate(startAt)} – ${formatDate(endAt)}`,
    },
    {
      name: 'balance',
      title: 'Başlangıç bakiyesi',
      number: true,
      cell: ({ startingBalance }) => (
        <>
          <span className="cell-label">Başlangıç </span>
          {formatMoney(startingBalance)}
        </>
      ),
    },
    {
      name: 'members',
      title: 'Üye',
      number: true,
      cell: ({ memberCount }) => (
        <>
          {formatQuantity(memberCount)}
          <span className="cell-label"> üye</span>
        </>
      ),
    },
  ];
}
