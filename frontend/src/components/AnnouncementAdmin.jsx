// P-11.11 – Duyuru yönetimi: liste, yeni duyuru, düzenleme ve silme (FR-ANN-01, 02, 03, 04)
import { useRef, useState } from 'react';
import { Link } from 'react-router';
import { deleteAnnouncement, getAnnouncements } from '../api/announcements.js';
import { formatQuantity } from '../lib/format.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import AnnouncementMeta from './AnnouncementMeta.jsx';
import Can from './Can.jsx';
import ConfirmDialog from './ConfirmDialog.jsx';
import EmptyState from './EmptyState.jsx';
import PagedList from './PagedList.jsx';
import TextButton from './TextButton.jsx';
import './AnnouncementAdmin.css';

const PAGE_SIZE = 10;

export default function AnnouncementAdmin() {
  const { page, goToPage } = useListParams();
  const [deleting, setDeleting] = useState(null); // silme sorusu açık olan duyuru
  const list = useRef(null);
  const announcements = useApi(() => getAnnouncements({ page: page - 1, size: PAGE_SIZE }), [page], {
    interval: 60_000,
    keepPrevious: true,
  });

  async function remove() {
    try {
      await deleteAnnouncement(deleting.id);
    } finally {
      await announcements.reload(); // hata olsa da: bu arada başkası silmiş olabilir
    }
  }

  return (
    <>
      <div className="admin-bar">
        <p role="status">
          {announcements.data && `${formatQuantity(announcements.data.totalElements)} duyuru`}
        </p>
        <Can permission="ANNOUNCEMENT_CREATE">
          <Link
            className="button button-primary"
            to="/yonetim/piyasa/duyurular/yeni"
            state={{ canGoBack: true }}
            data-testid="announcement-create"
          >
            Yeni duyuru
          </Link>
        </Can>
      </div>
      <div className="admin-announcements" ref={list} tabIndex={-1}>
        <PagedList
          list={announcements}
          noun="duyuru"
          empty={<EmptyState title="Henüz duyuru yok" />}
          refreshError="Duyurular yenilenemiyor. Son okunan hâlini görüyorsun."
          loadingRows={PAGE_SIZE * 3} // duyuru satırdan uzundur
          onPageChange={goToPage}
        >
          {(rows) =>
            rows.map((announcement) => (
              <Row key={announcement.id} announcement={announcement} onDelete={() => setDeleting(announcement)} />
            ))
          }
        </PagedList>
      </div>
      {deleting && (
        <ConfirmDialog
          title="Duyuru silinsin mi?"
          confirmText="Duyuruyu sil"
          doneText="Duyuru silindi"
          onConfirm={remove}
          onClose={() => setDeleting(null)}
          fallbackFocus={list}
        >
          <p>“{deleting.title}” herkesin listesinden kalkar. Geri alınamaz.</p>
        </ConfirmDialog>
      )}
    </>
  );
}

function Row({ announcement, onDelete }) {
  const { id, title, body } = announcement;

  return (
    <article data-testid={`admin-announcement-${id}`}>
      <h2>{title}</h2>
      <p className="admin-announcement-body">{body}</p>
      <AnnouncementMeta announcement={announcement} className="admin-announcement-meta" />
      <div className="admin-announcement-actions">
        <Can permission="ANNOUNCEMENT_UPDATE">
          <Link
            className="text-link"
            to={`/yonetim/piyasa/duyurular/${id}`}
            state={{ canGoBack: true }}
            aria-label={`${title}: düzenle`}
            data-testid={`announcement-edit-${id}`}
          >
            Düzenle
          </Link>
        </Can>
        <Can permission="ANNOUNCEMENT_DELETE">
          <TextButton
            danger
            aria-label={`${title}: sil`}
            data-testid={`announcement-delete-${id}`}
            onClick={onDelete}
          >
            Sil
          </TextButton>
        </Can>
      </div>
    </article>
  );
}
