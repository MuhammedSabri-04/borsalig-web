// P-11.9 – Ana sayfa: ligdeki sıran, kişisel portföyün, piyasalar ve duyurular (FR-LGE-10, 12, FR-PRT-03, FR-MKT-01, FR-ANN-01)
// P-11.10 – dar ekranda yönetim sayfaları, P-11.12 – takip ettiklerin (FR-WCH-02)
import { useState } from 'react';
import { Link } from 'react-router';
import { getAnnouncements } from '../api/announcements.js';
import { getLeagues, getRanking } from '../api/leagues.js';
import { getMarkets } from '../api/markets.js';
import { getPortfolio } from '../api/portfolios.js';
import { getWatchlists } from '../api/watchlists.js';
import { useAuth } from '../auth/AuthContext.jsx';
import AnnouncementMeta from '../components/AnnouncementMeta.jsx';
import Badge from '../components/Badge.jsx';
import Button from '../components/Button.jsx';
import Can from '../components/Can.jsx';
import JoinLeagueDialog from '../components/JoinLeagueDialog.jsx';
import LeagueStatus from '../components/LeagueStatus.jsx';
import LivePrice from '../components/LivePrice.jsx';
import Loading from '../components/Loading.jsx';
import Money from '../components/Money.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Profit from '../components/Profit.jsx';
import Section, { SectionBody } from '../components/Section.jsx';
import {
  formatDateTime,
  formatMarketHours,
  formatMoney,
  formatNamedProfit,
  formatProfit,
  formatQuantity,
} from '../lib/format.js';
import { useMenu } from '../lib/menu.js';
import { useApi } from '../lib/useApi.js';
import { usePageTitle } from '../lib/usePageTitle.js';
import { usePortfolioChoice } from '../lib/usePortfolioChoice.js';
import './HomePage.css';

const LIVE = 5_000; // fiyatla değişen değerler
const SLOW = 60_000; // lig listesi, piyasa durumu, duyurular

export default function HomePage() {
  usePageTitle('Ana sayfa');
  const { can } = useAuth();
  const seesLeagues = can('LEAGUE_READ');
  const plays = seesLeagues && can('LEAGUE_JOIN');
  const hasPortfolio = can('PORTFOLIO_READ');
  const watches = can('WATCHLIST_MANAGE');

  // Oyuncunun liglerinin hepsi okunur, süreni ve başlamamışı burada seçilir. Diğer roller son 3 ligi görür.
  const leagues = useApi(
    async () => {
      if (!seesLeagues) return [];
      const query = plays ? { scope: 'mine', size: 100 } : { scope: 'all', size: 3 };
      return (await getLeagues(query)).content;
    },
    [seesLeagues, plays],
    { interval: SLOW },
  );
  const { first, others } = splitLeagues(leagues.data ?? []);
  const watchlists = useApi(async () => (watches ? getWatchlists() : []), [watches], { interval: LIVE });
  // Bu iki bölümün boyu belli olana kadar sütun gri kalır, piyasalar göründükten sonra aşağı itilmez.
  // Gri satırlar bölümlerden uzundur: sayfa kısa kalsaydı geri dönünce eski yerine kaydırılamazdı.
  const waiting = (plays && leagues.loading) || (watches && watchlists.loading);

  return (
    <>
      {plays || hasPortfolio ? (
        <>
          {/* Sayfa lig bloğuyla açılır. Başlık ekranda yer tutmaz, ekran okuyucu yine okur. */}
          <h1 className="visually-hidden">Ana sayfa</h1>
          <div className="home-top">
            {plays && <MyLeague leagues={leagues} league={first} />}
            {hasPortfolio && <PersonalPortfolio />}
          </div>
        </>
      ) : (
        <PageHeader title="Ana sayfa" />
      )}
      <div className="home-rest">
        {waiting && <Loading rows={16} />}
        <div hidden={waiting}>
          <AdminPages />
          {watches && <Watched watchlists={watchlists} />}
          {plays && others.length > 0 && <OtherLeagues leagues={others} first={first} />}
          {seesLeagues && !plays && <LatestLeagues leagues={leagues} />}
          <Markets />
        </div>
        <Announcements />
      </div>
    </>
  );
}

// first: sırası üstte görünen, süren en yeni lig. others: kalan süren ligler, sonra başlamamışlar.
function splitLeagues(leagues) {
  const [first, ...active] = leagues.filter(({ status, leftAt }) => status === 'ACTIVE' && !leftAt);
  const pending = leagues.filter(({ status }) => status === 'PENDING');
  return { first, others: [...active, ...pending].slice(0, 3) };
}

function MyLeague({ leagues, league }) {
  return (
    <section className="home-league" aria-label="Ligdeki sıran" data-testid="home-league">
      <SectionBody source={leagues} rows={4} testid="home-league">
        {() => (league ? <Standing key={league.id} league={league} /> : <NoLeague />)}
      </SectionBody>
    </section>
  );
}

// Kullanıcının satırı ile hemen üstündeki ve altındaki kişi
function Standing({ league }) {
  const { user } = useAuth();
  const ranking = useApi(() => getRanking(league.id), [league.id], { interval: LIVE });

  return (
    <>
      <div className="home-league-head">
        <h2 data-testid="home-league-name">{league.name}</h2>
        <p data-testid="home-league-date">
          Bitiş {formatDateTime(league.endAt)}, {formatQuantity(league.memberCount)} üye
        </p>
      </div>
      <SectionBody source={ranking} rows={3} testid="home-league">
        {(members) => {
          const own = members.findIndex(({ userId }) => userId === user.id);
          return (
            <ul className="home-ranking">
              {members.slice(Math.max(own - 1, 0), own + 2).map((member) => (
                <li key={member.userId} data-testid={`home-rank-${member.rank}`}>
                  {member.userId === user.id ? <OwnRank league={league} member={member} /> : <Rank member={member} />}
                </li>
              ))}
            </ul>
          );
        }}
      </SectionBody>
    </>
  );
}

function Rank({ member: { rank, displayName, totalValue } }) {
  return (
    <div className="home-rank">
      <span className="home-rank-number">{rank}</span>
      <span>{displayName}</span>
      <span>{formatMoney(totalValue)}</span>
    </div>
  );
}

function OwnRank({ league, member: { rank, totalValue, profitLoss } }) {
  return (
    <Link className="home-rank home-rank-own" to={`/ligler/${league.id}?tab=ranking`} data-testid="home-rank-own">
      <span className="home-rank-number">{rank}</span>
      <span>
        <strong>Sen</strong>
        <small>Sıralamayı aç</small>
      </span>
      <span>
        <strong>{formatMoney(totalValue)}</strong>
        <Profit value={profitLoss}>{formatProfit(profitLoss)}</Profit>
      </span>
    </Link>
  );
}

function NoLeague() {
  const [joining, setJoining] = useState(false);

  return (
    <div className="home-no-league">
      <h2>Devam eden bir ligin yok</h2>
      <p>Lig kur ya da arkadaşının davet koduyla katıl.</p>
      <div>
        <Can permission="LEAGUE_CREATE">
          <Link
            className="button button-secondary"
            to="/ligler/yeni"
            state={{ canGoBack: true }}
            data-testid="home-create-league"
          >
            Lig oluştur
          </Link>
        </Can>
        <Button variant="secondary" data-testid="home-join-league" onClick={() => setJoining(true)}>
          Koduyla katıl
        </Button>
      </div>
      {joining && <JoinLeagueDialog onClose={() => setJoining(false)} />}
    </div>
  );
}

function PersonalPortfolio() {
  const { portfolios, choose, error, reload } = usePortfolioChoice();
  const personal = portfolios.find(({ leagueId }) => leagueId === null);
  const detail = useApi(async () => personal && getPortfolio(personal.id), [personal?.id], { interval: LIVE });

  return (
    <Section
      className="home-portfolio"
      title="Kişisel portföy"
      action={
        // Portföy sayfası son seçilen portföyü hatırlar, buradan gidince kişisel portföy açılsın.
        <Link
          className="text-link"
          to="/portfoy"
          onClick={() => personal && choose(personal.id)}
          data-testid="home-portfolio-link"
        >
          Portföye git
        </Link>
      }
      source={personal ? detail : { error, reload }}
      rows={2}
      testid="home-portfolio"
    >
      {({ totalValue, profitLoss, availableCash }) => (
        <>
          <Money text={formatMoney(totalValue)} data-testid="home-portfolio-total" />
          <Profit value={profitLoss} data-testid="home-portfolio-profit">
            {formatNamedProfit(profitLoss)}
          </Profit>
          <p>
            <span>Kullanılabilir nakit</span>
            <strong data-testid="home-portfolio-cash">{formatMoney(availableCash)}</strong>
          </p>
        </>
      )}
    </Section>
  );
}

// Geniş ekranda aynı bağlantılar solda hep açıktır, bölüm orada görünmez (CSS).
function AdminPages() {
  const group = useMenu().find(({ name }) => name === 'admin');
  if (!group) return null;

  return (
    <Section className="home-admin" title={group.title} source={{ data: group.items }} testid="home-admin">
      {(items) => (
        <ul className="home-rows">
          {items.map(({ name, to, text }) => (
            <li key={name}>
              <Link to={to} data-testid={`home-admin-${name}`}>
                {text}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

// Varlığı olan ilk liste. Takip sayfası da ondan açılır.
function Watched({ watchlists }) {
  const list = watchlists.data?.find(({ items }) => items.length > 0);

  return (
    <Section
      title="Takip ettiklerim"
      action={
        <Link className="text-link" to={list ? `/takip?list=${list.id}` : '/takip'} data-testid="home-watchlist-link">
          Listeyi aç
        </Link>
      }
      source={watchlists}
      rows={5}
      testid="home-watchlist"
    >
      {() =>
        list ? (
          <ul className="home-rows home-watched">
            {list.items.slice(0, 5).map(({ instrumentId, symbol, name, currentPrice, active }) => (
              <li key={instrumentId}>
                <Link to={`/varliklar/${instrumentId}`} data-testid={`home-watch-${symbol}`}>
                  <strong>{symbol}</strong>
                  <span>
                    {name} {!active && <Badge>Pasif</Badge>}
                  </span>
                  <LivePrice value={currentPrice} />
                </Link>
              </li>
            ))}
          </ul>
        ) : (
          <p className="home-empty">Takip ettiğin varlık yok. Bir varlığın sayfasından listene ekleyebilirsin.</p>
        )
      }
    </Section>
  );
}

const leaguesLink = (
  <Link className="text-link" to="/ligler" data-testid="home-leagues-link">
    Liglere git
  </Link>
);

function OtherLeagues({ leagues, first }) {
  const noun = leagues.length === 1 ? 'ligin' : 'liglerin';

  return (
    <Section
      title={first ? `Diğer ${noun}` : `Başlamamış ${noun}`}
      action={leaguesLink}
      source={{ data: leagues }}
      testid="home-leagues"
    >
      {() => (
        <LeagueRows leagues={leagues}>
          {(league) =>
            league.status === 'ACTIVE' ? (
              <RankText leagueId={league.id} />
            ) : (
              `Başlangıç ${formatDateTime(league.startAt)}`
            )
          }
        </LeagueRows>
      )}
    </Section>
  );
}

function LatestLeagues({ leagues }) {
  return (
    <Section title="Ligler" action={leaguesLink} source={leagues} rows={3} testid="home-leagues">
      {(rows) =>
        rows.length > 0 ? (
          <LeagueRows leagues={rows}>{(league) => <LeagueStatus league={league} />}</LeagueRows>
        ) : (
          <p className="home-empty">Henüz lig yok</p>
        )
      }
    </Section>
  );
}

// children(lig): satırın sağında yazan
function LeagueRows({ leagues, children }) {
  return (
    <ul className="home-rows">
      {leagues.map((league) => (
        <li key={league.id}>
          <Link to={`/ligler/${league.id}`} data-testid={`home-league-${league.id}`}>
            <span>{league.name}</span>
            <span>{children(league)}</span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

// "6 kişide 5. sıradasın"
function RankText({ leagueId }) {
  const { user } = useAuth();
  const { data, error } = useApi(() => getRanking(leagueId), [leagueId], { interval: LIVE });
  const own = data?.find(({ userId }) => userId === user.id);

  if (own) return `${formatQuantity(data.length)} kişide ${formatQuantity(own.rank)}. sıradasın`;
  return error ? 'Sıran okunamadı' : null;
}

function Markets() {
  const markets = useApi(getMarkets, [], { interval: SLOW });

  return (
    <Section
      title="Piyasalar"
      action={
        <Link className="text-link" to="/piyasalar" data-testid="home-markets-link">
          Varlıkları gör
        </Link>
      }
      source={markets}
      rows={4}
      testid="home-markets"
    >
      {(rows) => (
        <ul className="home-rows home-markets">
          {rows.map((market) => (
            <li key={market.code} data-testid={`home-market-${market.code}`}>
              <strong>{market.code}</strong>
              <span>{formatMarketHours(market)}</span>
              <span className={market.open ? 'home-market-open' : undefined}>{market.open ? 'Açık' : 'Kapalı'}</span>
            </li>
          ))}
        </ul>
      )}
    </Section>
  );
}

function Announcements() {
  const announcements = useApi(() => getAnnouncements({ size: 3 }), [], { interval: SLOW });

  return (
    <Section
      title="Duyurular"
      action={
        <Link className="text-link" to="/duyurular" data-testid="home-announcements-link">
          Tümünü gör
        </Link>
      }
      source={announcements}
      rows={7} // duyuru satırdan uzundur
      testid="home-announcements"
    >
      {({ content }) =>
        content.length > 0 ? (
          <ul className="home-announcements">
            {content.map((announcement) => (
              <li key={announcement.id}>
                <h3>
                  <Link
                    to={`/duyurular#duyuru-${announcement.id}`}
                    data-testid={`home-announcement-${announcement.id}`}
                  >
                    {announcement.title}
                  </Link>
                </h3>
                <p className="home-announcement-body">{announcement.body}</p>
                <AnnouncementMeta announcement={announcement} className="home-announcement-meta" />
              </li>
            ))}
          </ul>
        ) : (
          <p className="home-empty">Henüz duyuru yok</p>
        )
      }
    </Section>
  );
}
