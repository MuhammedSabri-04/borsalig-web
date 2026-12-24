// P-11.2 – Varlıklar, fiyat geçmişi ve sektörler (FR-MKT-02…05)
import { request } from './client.js';

// query: { market: 'BIST', sector: 3, q: 'thy', page: 0, size: 20 }, hepsi isteğe bağlı
export const searchInstruments = (query) => request('GET', '/instruments', { query });

export const getInstrument = (id) => request('GET', `/instruments/${id}`);

// Eskiden yeniye son limit kayıt
export const getPrices = (id, limit) => request('GET', `/instruments/${id}/prices`, { query: { limit } });

export const getSectors = () => request('GET', '/sectors');
