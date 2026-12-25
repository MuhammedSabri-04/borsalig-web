// P-11.11 – Piyasa yönetimi: varlıklar, piyasalar, sektörler, simülatör ve piyasa olayı (FR-MKT-06…12, FR-SIM-08…10)
import { request } from './client.js';

// instrument: { marketId, sectorId, symbol, name, initialPrice }
export const createInstrument = (instrument) => request('POST', '/admin/instruments', { body: instrument });

// instrument: { name, sectorId, active }. Sembol, piyasa ve fiyat bu yolla değişmez.
export const updateInstrument = (id, instrument) => request('PUT', `/admin/instruments/${id}`, { body: instrument });

export const deleteInstrument = (id) => request('DELETE', `/admin/instruments/${id}`);

// market: { code, name, currency, openTime, closeTime, commissionRate, weekendOpen, active }
export const createMarket = (market) => request('POST', '/admin/markets', { body: market });

export const updateMarket = (id, market) => request('PUT', `/admin/markets/${id}`, { body: market });

export const deleteMarket = (id) => request('DELETE', `/admin/markets/${id}`);

export const createSector = (name) => request('POST', '/admin/sectors', { body: { name } });

export const updateSector = (id, name) => request('PUT', `/admin/sectors/${id}`, { body: { name } });

export const deleteSector = (id) => request('DELETE', `/admin/sectors/${id}`);

export const getSimulator = () => request('GET', '/admin/simulator');

export const pauseSimulator = () => request('POST', '/admin/simulator/pause');

export const resumeSimulator = () => request('POST', '/admin/simulator/resume');

// event: { targetType: 'MARKET' | 'SECTOR', targetId, percent }. Cevap: { affectedInstruments }
export const applyMarketEvent = (event) => request('POST', '/admin/market-events', { body: event });
