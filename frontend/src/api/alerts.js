// P-11.12 – Fiyat alarmları (FR-ALR-01, 06, 07). Düzenleme yoktur (FR-ALR-04).
import { request } from './client.js';

// query: { page, size }
export const getAlerts = (query) => request('GET', '/alerts', { query });

// alert: { instrumentId, condition: 'ABOVE' | 'BELOW', targetPrice }
export const createAlert = (alert) => request('POST', '/alerts', { body: alert });

export const deleteAlert = (id) => request('DELETE', `/alerts/${id}`);
