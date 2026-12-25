// P-11.11 – Özet rapor (FR-RPT-01)
import { request } from './client.js';

export const getReport = () => request('GET', '/admin/reports');
