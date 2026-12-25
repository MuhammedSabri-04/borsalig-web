// P-11.12 – Takip ettiklerim: listeler, varlıkları ve canlı fiyatları (FR-WCH-01…06)
import { useRef, useState } from 'react';
import { Link } from 'react-router';
import { deleteWatchlist, getWatchlists, removeFromWatchlist } from '../api/watchlists.js';
import Badge from '../components/Badge.jsx';
import Button from '../components/Button.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import DataTable from '../components/DataTable.jsx';
import EmptyState from '../components/EmptyState.jsx';
import ErrorView from '../components/ErrorView.jsx';
import LivePrice from '../components/LivePrice.jsx';
import Loading from '../components/Loading.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RefreshError from '../components/RefreshError.jsx';
import Tabs from '../components/Tabs.jsx';
import TextButton from '../components/TextButton.jsx';
import { useToast } from '../components/Toast.jsx';
import WatchlistDialog from '../components/WatchlistDialog.jsx';
import { formatQuantity } from '../lib/format.js';
import { useAction } from '../lib/useAction.js';
import { useApi } from '../lib/useApi.js';
import { useListParams } from '../lib/useListParams.js';
import './WatchlistPage.css';

export default function WatchlistPage() {
  const { params, changeFilter } = useListParams();
  const watchlists = useApi(getWatchlists, [], { interval: 5_000 });
  // Açık olan pencerenin listesi. Pencereler sayfada durur: liste silinip ekrandan kalkınca onlar kapanmaz.
  const [naming, setNaming] = useState(null); // yeni listede boş nesne
  const [deleting, setDeleting] = useState(null);
  const page = useRef(null);

  const { data: lists, error, loading, reload } = watchlists;
  // Adreste liste yoksa ya da silinmiş bir liste varsa ilki açılır.
  const selected = lists?.find(({ id }) => String(id) === params.get('list')) ?? lists?.[0];

  // replace: geri tuşu listelerde değil sayfalarda gezer.
  const openList = (id) => changeFilter('list', id, { replace: true });

  async function onNamed({ id }) {
    await reload();
    if (page.current) openList(id); // istek sürerken başka sayfaya geçilmişse adres değişmez
  }

  async function remove() {
    try {
      await deleteWatchlist(deleting.id);
    } finally {
      await reload(); // hata olsa da: liste başka sekmede silinmiş olabilir
    }
  }

  return (
    <div className="watchlist-page" ref={page} tabIndex={-1}>
      <PageHeader title="Takip ettiklerim">
        {selected && (
          <Button data-testid="watchlist-create" onClick={() => setNaming({})}>
            Yeni liste
          </Button>
        )}
      </PageHeader>
      {loading && <Loading rows={8} />}
      {!lists && error && <ErrorView error={error} onRetry={reload} />}
      {lists?.length === 0 && <NoLists onCreate={() => setNaming({})} />}
      {selected && (
        <>
          <Tabs
            label="Liste"
            options={lists.map(({ id, name }) => ({ value: id, text: name, testid: `watchlist-tab-${id}` }))}
            value={selected.id}
            onChange={openList}
          />
          <Watchlist
            key={selected.id}
            list={selected}
            refreshFailed={Boolean(error)}
            page={page}
            onReload={reload}
            onRename={() => setNaming(selected)}
            onDelete={() => setDeleting(selected)}
          />
        </>
      )}
      {naming && <WatchlistDialog watchlist={naming} onSaved={onNamed} onClose={() => setNaming(null)} />}
      {deleting && (
        <ConfirmDialog
          title={`${deleting.name} silinsin mi?`}
          confirmText="Listeyi sil"
          doneText="Liste silindi"
          onConfirm={remove}
          onClose={() => setDeleting(null)}
          fallbackFocus={page}
        >
          <p>İçindeki varlıklar takipten çıkar, portföyün ve alarmların değişmez.</p>
        </ConfirmDialog>
      )}
    </div>
  );
}

// page: basılan düğme işlemden sonra kalkınca klavye odağının gideceği yer
function Watchlist({ list, refreshFailed, page, onReload, onRename, onDelete }) {
  const showToast = useToast();

  const removal = useAction(async ({ instrumentId, symbol }) => {
    try {
      await removeFromWatchlist(list.id, instrumentId);
      showToast(`${symbol} listeden çıkarıldı`);
    } finally {
      page.current?.focus({ preventScroll: true });
      await onReload(); // hata olsa da: varlık başka sekmede çıkarılmış olabilir
    }
  });

  return (
    <>
      <div className="watchlist-bar">
        <p role="status" data-testid="watchlist-count">
          {list.items.length === 0 ? 'Boş liste' : `${formatQuantity(list.items.length)} varlık`}
        </p>
        <TextButton data-testid="watchlist-rename" onClick={onRename}>
          Yeniden adlandır
        </TextButton>
        <TextButton danger data-testid="watchlist-delete" onClick={onDelete}>
          Listeyi sil
        </TextButton>
      </div>
      {refreshFailed && <RefreshError />}
      {list.items.length > 0 ? (
        <DataTable
          name="watchlist"
          label={list.name}
          columns={columnsFor(removal)}
          rows={list.items}
          rowTestid={({ symbol }) => `watchlist-row-${symbol}`}
        />
      ) : (
        <EmptyState title="Bu listede varlık yok">
          <p>Bir varlığın sayfasını aç, “Takip listesine ekle” düğmesine bas.</p>
          <Link className="button button-primary" to="/piyasalar" data-testid="go-markets">
            Piyasalara git
          </Link>
        </EmptyState>
      )}
    </>
  );
}

function NoLists({ onCreate }) {
  return (
    <EmptyState title="Henüz listen yok">
      <p>Takip etmek istediğin varlıkları bir listede topla, fiyatlarını tek yerden gör.</p>
      <div className="watchlist-start">
        <Button data-testid="watchlist-create" onClick={onCreate}>
          Liste oluştur
        </Button>
        <Link className="button button-secondary" to="/piyasalar" data-testid="go-markets">
          Piyasalara git
        </Link>
      </div>
    </EmptyState>
  );
}

function columnsFor(removal) {
  return [
    {
      name: 'symbol',
      title: 'Sembol',
      cell: ({ instrumentId, symbol }) => (
        <Link className="row-link" to={`/varliklar/${instrumentId}`} data-testid={`watchlist-link-${symbol}`}>
          {symbol}
        </Link>
      ),
    },
    {
      name: 'name',
      title: 'Ad',
      cell: ({ name, active }) => (
        <>
          {name} {!active && <Badge>Pasif</Badge>}
        </>
      ),
    },
    { name: 'price', title: 'Fiyat', number: true, cell: ({ currentPrice }) => <LivePrice value={currentPrice} /> },
    {
      name: 'action',
      title: 'Listeden çıkar',
      titleHidden: true,
      cell: (item) => (
        <TextButton
          aria-label={`${item.symbol} varlığını listeden çıkar`}
          aria-disabled={removal.busy}
          data-testid={`watchlist-remove-${item.symbol}`}
          onClick={() => removal.run(item)}
        >
          Listeden çıkar
        </TextButton>
      ),
    },
  ];
}
