// P-11.2 – Duyurular (FR-ANN-01)
import { request } from './client.js';

// query: { page, size }
export const getAnnouncements = (query) => request('GET', '/announcements', { query });
