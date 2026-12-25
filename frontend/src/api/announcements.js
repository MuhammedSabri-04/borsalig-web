// P-11.2 – Duyurular (FR-ANN-01), P-11.11 – yayınlama, düzenleme, silme (FR-ANN-02, 03, 04)
import { request } from './client.js';

// query: { page, size }
export const getAnnouncements = (query) => request('GET', '/announcements', { query });

// Backend'de tek duyuru okuma adresi yoktur, kayıt listede aranır. Bulunamazsa null döner.
export async function findAnnouncement(id) {
  for (let page = 0; ; page += 1) {
    const { content, totalPages } = await getAnnouncements({ page, size: 100 });
    const found = content.find((announcement) => announcement.id === Number(id));
    if (found || page + 1 >= totalPages) return found ?? null;
  }
}

// announcement: { title, body }
export const createAnnouncement = (announcement) => request('POST', '/announcements', { body: announcement });

export const updateAnnouncement = (id, announcement) =>
  request('PUT', `/announcements/${id}`, { body: announcement });

export const deleteAnnouncement = (id) => request('DELETE', `/announcements/${id}`);
