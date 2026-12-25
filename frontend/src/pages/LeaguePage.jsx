// P-11.8 – Lig: başlık, sıralama ve bilgi (FR-LGE-11, 12, 13, 14, 16, 25)
import { useState } from 'react';
import { useLocation, useParams, useSearchParams } from 'react-router';
import { getLeague, getRanking } from '../api/leagues.js';
import { useAuth } from '../auth/AuthContext.jsx';
import DataTable from '../components/DataTable.jsx';
import DetailHeader from '../components/DetailHeader.jsx';
import ErrorView from '../components/ErrorView.jsx';
import LeagueInfo from '../components/LeagueInfo.jsx';
import LeagueNotFound from '../components/LeagueNotFound.jsx';
import LeagueStatus from '../components/LeagueStatus.jsx';
import Loading from '../components/Loading.jsx';
import Profit from '../components/Profit.jsx';
import RefreshError from '../components/RefreshError.jsx';
import Tabs from '../components/Tabs.jsx';
import { formatDateTime, formatMoney, formatProfit } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { usePageTitle } from '../lib/usePageTitle.js';
import './LeaguePage.css';

const TABS = [
  { value: 'ranking', text: 'Sıralama', testid: 'league-tab-ranking' },
  { value: 'info', text: 'Bilgi', testid: 'league-tab-info' },
];

const RANKING_NOTES = {
  PENDING: 'Lig henüz başlamadı, herkes aynı bakiyede.',
  FINISHED: 'Sıralama bitiş anındaki değerlerle sabitlendi.',
};

export default function LeaguePage() {
  const { id } = useParams();
  // İkisi de her durumda yenilenir. Biten ligde de: lig saatinde "Bitti" olur ama değerleri bitiş görevi
  // birkaç saniye sonra sabitler, sayfa o arada okuduğu sıralamada kalmasın.
  const league = useApi(() => getLeague(id), [id], { interval: 5_000 });
  const ranking = useApi(() => getRanking(id), [id], { interval: 5_000 });

  // Eldeki veriden önce bakılır: sayfa açıkken silinen lig ekranda kalmasın. 400: adresteki id sayı değil.
  if ([400, 404].includes(league.error?.status)) return <LeagueNotFound />;
  if (league.loading) return <Loading rows={8} />;
  if (!league.data) return <ErrorView error={league.error} onRetry={league.reload} />;

  return (
    <League
      key={league.data.id}
      league={league.data}
      ranking={ranking}
      refreshFailed={Boolean(league.error || (ranking.error && ranking.data))}
      onChange={() => Promise.all([league.reload(), ranking.reload()])}
    />
  );
}

function League({ league, ranking, refreshFailed, onChange }) {
  const [params, setParams] = useSearchParams();
  const { state } = useLocation();
  // Başlamamış ligde gereken şey davet kodu ve üyelerdir. İlk hâliyle kalır: lig başlayınca sekme kendiliğinden değişmez.
  const [firstTab] = useState(league.status === 'PENDING' ? 'info' : 'ranking');
  const tab = TABS.find(({ value }) => value === params.get('tab'))?.value ?? firstTab;

  function openTab(next) {
    // replace: geri tuşu sekmelerde değil sayfalarda gezer. state: "Ligler" bağlantısı listedeki yerini unutmasın.
    setParams({ tab: next }, { replace: true, preventScrollReset: true, state });
  }

  return (
    <>
      <LeagueHeader league={league} winner={league.status === 'FINISHED' ? ranking.data?.[0] : undefined} />
      {refreshFailed && <RefreshError>Lig yenilenemiyor. Son okunan hâlini görüyorsun.</RefreshError>}
      <Tabs label="Lig" options={TABS} value={tab} onChange={openTab} />
      {tab === 'ranking' ? (
        <Ranking status={league.status} ranking={ranking} />
      ) : (
        <LeagueInfo league={league} onChange={onChange} />
      )}
    </>
  );
}

function LeagueHeader({ league, winner }) {
  usePageTitle(league.name);
  const { user } = useAuth();
  const from = useLocation().state?.from ?? ''; // listeden gelindiyse sekmesi ve sayfası
  const pending = league.status === 'PENDING';

  return (
    <DetailHeader back={{ to: `/ligler${from}`, text: 'Ligler', testid: 'back-to-leagues' }}>
      <div className="detail-name league-heading">
        <h1 data-testid="league-title">{league.name}</h1>
        <LeagueStatus league={league} data-testid="league-status" />
        <p data-testid="league-date">
          {pending ? 'Başlangıç' : 'Bitiş'} {formatDateTime(pending ? league.startAt : league.endAt)}
        </p>
      </div>
      {winner && (
        <div className="detail-now league-winner">
          <span>Kazanan</span>
          <strong className={winner.userId === user.id ? 'league-winner-own' : undefined} data-testid="league-winner">
            {winner.userId === user.id ? 'Sen' : winner.displayName}
          </strong>
          <span>{formatMoney(winner.totalValue)}</span>
        </div>
      )}
    </DetailHeader>
  );
}

function Ranking({ status, ranking }) {
  const { user } = useAuth();
  const { data, error, loading, reload } = ranking;
  const isOwn = ({ userId }) => userId === user.id;

  if (loading) return <Loading rows={8} />;
  if (!data) return <ErrorView error={error} onRetry={reload} />;

  return (
    <>
      {RANKING_NOTES[status] && (
        <p className="ranking-note" data-testid="ranking-note">
          {RANKING_NOTES[status]}
        </p>
      )}
      <DataTable
        name="ranking"
        label="Sıralama"
        columns={rankingColumns(isOwn)}
        rows={data}
        rowTestid={({ rank }) => `ranking-row-${rank}`}
        isOwn={isOwn}
      />
    </>
  );
}

// Sıra ve değerler cevaptan okunur, burada sıralanmaz (FR-LGE-12).
function rankingColumns(isOwn) {
  return [
    { name: 'rank', title: 'Sıra', cell: ({ rank }) => rank },
    {
      name: 'name',
      title: 'Ad',
      cell: (member) => (
        <span data-testid={`ranking-name-${member.rank}`}>{isOwn(member) ? 'Sen' : member.displayName}</span>
      ),
    },
    {
      name: 'total',
      title: 'Toplam varlık',
      number: true,
      cell: ({ rank, totalValue }) => (
        <span data-testid={`ranking-total-${rank}`}>{formatMoney(totalValue)}</span>
      ),
    },
    {
      name: 'profit',
      title: 'Kâr/zarar',
      number: true,
      cell: ({ rank, profitLoss }) => (
        <Profit value={profitLoss} data-testid={`ranking-profit-${rank}`}>
          {formatProfit(profitLoss)}
        </Profit>
      ),
    },
  ];
}
