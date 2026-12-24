// P-11.2 – Piyasalar (FR-MKT-01)
import { request } from './client.js';

export const getMarkets = () => request('GET', '/markets');
