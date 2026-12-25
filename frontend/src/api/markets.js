// P-11.2 – Piyasalar (FR-MKT-01), P-11.11 – pasifler dahil liste
import { request } from './client.js';

// Pasif piyasa sadece MARKET_MANAGE yetkisi olana gelir. Yönetim sayfaları bunu kullanır.
export const getAllMarkets = () => request('GET', '/markets');

// Kullanıcı sayfaları: yönetici de ana sayfada, piyasalarda ve lig formunda herkesin gördüğünü görür.
export const getMarkets = async () => (await getAllMarkets()).filter(({ active }) => active);
