// P-11.2 – Portföyler ve gerçekleşen işlemler (FR-PRT-02…05, 07)
import { request } from './client.js';

export const getPortfolios = () => request('GET', '/portfolios');

export const getPortfolio = (id) => request('GET', `/portfolios/${id}`);

// query: { page, size }
export const getTrades = (id, query) => request('GET', `/portfolios/${id}/trades`, { query });
