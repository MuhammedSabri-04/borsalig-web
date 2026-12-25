// P-11.7 – Sayfalı listenin ortak hâlleri: yükleniyor, hata, boş, kayıtlar ve sayfalama
import Button from './Button.jsx';
import EmptyState from './EmptyState.jsx';
import ErrorView from './ErrorView.jsx';
import Loading from './Loading.jsx';
import Pagination from './Pagination.jsx';
import RefreshError from './RefreshError.jsx';

// list: useApi'nin cevabı, data'sı backend'in sayfası ({ content, page, totalElements, totalPages }).
// noun: listelenen şeyin adı ("varlık"). empty: hiç kayıt yokken görünecek EmptyState.
// loadingRows: dolu bir sayfadan kısa olmamalı. Geri tuşunda kaydırma yeri liste gelmeden geri yüklenir, kısa sayfada kaybolur.
// children(kayıtlar): kayıtların çizimi.
export default function PagedList({ list, noun, empty, refreshError, loadingRows, onPageChange, children }) {
  const { data, error, loading, reload } = list;

  if (loading) return <Loading rows={loadingRows} />;
  if (!data) return <ErrorView error={error} onRetry={reload} />;
  if (data.totalElements === 0) return empty;
  if (data.content.length === 0) {
    return (
      <EmptyState title={`Bu sayfada ${noun} yok`}>
        <Button data-testid="first-page" onClick={() => onPageChange(1)}>
          İlk sayfaya dön
        </Button>
      </EmptyState>
    );
  }

  return (
    <>
      {error && <RefreshError>{refreshError}</RefreshError>}
      {children(data.content)}
      <Pagination page={data.page + 1} totalPages={data.totalPages} onChange={onPageChange} />
    </>
  );
}
