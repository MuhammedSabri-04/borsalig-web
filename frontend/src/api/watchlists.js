// P-11.12 – Takip listeleri (FR-WCH-01…06)
import { request } from './client.js';

// Kullanıcının bütün listeleri, varlıkları ve fiyatlarıyla: [{ id, name, items: [{ instrumentId, symbol, … }] }]
export const getWatchlists = () => request('GET', '/watchlists');

export const createWatchlist = (name) => request('POST', '/watchlists', { body: { name } });

export const renameWatchlist = (id, name) => request('PUT', `/watchlists/${id}`, { body: { name } });

export const deleteWatchlist = (id) => request('DELETE', `/watchlists/${id}`);

export const addToWatchlist = (id, instrumentId) =>
  request('POST', `/watchlists/${id}/items`, { body: { instrumentId } });

export const removeFromWatchlist = (id, instrumentId) =>
  request('DELETE', `/watchlists/${id}/items/${instrumentId}`);
