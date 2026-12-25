// P-11.9 – Duyuruyu kim, ne zaman yazdı: "Barış Güneş, 24.12.2026 09:40, düzenlendi" (FR-ANN-01)
import { formatDateTime } from '../lib/format.js';

export default function AnnouncementMeta({ announcement, ...rest }) {
  const { authorName, publishedAt, updatedAt } = announcement;

  return (
    <p {...rest}>
      {authorName}, {formatDateTime(publishedAt)}
      {updatedAt && ', düzenlendi'}
    </p>
  );
}
