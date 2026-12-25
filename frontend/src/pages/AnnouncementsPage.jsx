// P-11.9 – Duyurular: bütün duyurular tam metniyle, yeniden eskiye (FR-ANN-01)
import { useEffect } from 'react';
import { useLocation, useNavigationType } from 'react-router';
import { getAnnouncements } from '../api/announcements.js';
import AnnouncementMeta from '../components/AnnouncementMeta.jsx';
import EmptyState from '../components/EmptyState.jsx';
import PagedList from '../components/PagedList.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import './AnnouncementsPage.css';

const PAGE_SIZE = 10;

export default function AnnouncementsPage() {
  const { page, goToPage } = useListParams();
  const announcements = useApi(
    () => getAnnouncements({ page: page - 1, size: PAGE_SIZE }), // API'de sayfa 0'dan başlar
    [page],
    { interval: 60_000, keepPrevious: true },
  );

  return (
    <div className="announcements">
      <PageHeader title="Duyurular" />
      <PagedList
        list={announcements}
        noun="duyuru"
        empty={<EmptyState title="Henüz duyuru yok" />}
        refreshError="Duyurular yenilenemiyor. Son okunan hâlini görüyorsun."
        loadingRows={PAGE_SIZE * 3} // duyuru satırdan uzundur
        onPageChange={goToPage}
      >
        {(rows) => <Rows rows={rows} stale={announcements.stale} />}
      </PagedList>
    </div>
  );
}

function Rows({ rows, stale }) {
  useScrollToHash();

  return (
    <div className="announcement-list" aria-busy={stale}>
      {rows.map((announcement) => (
        <article
          key={announcement.id}
          id={`duyuru-${announcement.id}`}
          data-testid={`announcement-${announcement.id}`}
        >
          <h2 data-testid={`announcement-title-${announcement.id}`}>{announcement.title}</h2>
          <AnnouncementMeta announcement={announcement} data-testid={`announcement-meta-${announcement.id}`} />
          <p className="announcement-body" data-testid={`announcement-body-${announcement.id}`}>
            {announcement.body}
          </p>
        </article>
      ))}
    </div>
  );
}

// Ana sayfada başlığına basılan duyuru (#duyuru-12) liste gelince ekrana kaydırılır.
// POP: geri tuşu ve yenileme. O zaman kullanıcının bıraktığı yer korunur.
function useScrollToHash() {
  const { hash } = useLocation();
  const type = useNavigationType();

  useEffect(() => {
    if (hash && type !== 'POP') document.getElementById(hash.slice(1))?.scrollIntoView();
  }, [hash, type]);
}
