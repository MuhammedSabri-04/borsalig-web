// P-11.2 – Emirler (FR-TRD-01, 02, 18, 22)
import { request } from './client.js';

// order: { portfolioId, instrumentId, side: 'BUY', type: 'MARKET', quantity: 10 }
export const createOrder = (order) => request('POST', '/orders', { body: order });

// query: { portfolioId, page, size }
export const getOrders = (query) => request('GET', '/orders', { query });

export const cancelOrder = (id) => request('POST', `/orders/${id}/cancel`);
