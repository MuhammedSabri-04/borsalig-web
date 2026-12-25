// P-11.2 – Kayıt, giriş, çıkış (FR-AUTH-01, 05, 15)
import { request } from './client.js';

// Cevap girişinkiyle aynıdır (token da taşır). Web token'ı kullanmaz, kayıttan sonra giriş sayfası açılır.
export const register = (displayName, email, password) =>
  request('POST', '/auth/register', { body: { displayName, email, password }, anonymous: true });

export const login = (email, password) =>
  request('POST', '/auth/login', { body: { email, password }, anonymous: true });

export const logout = () => request('POST', '/auth/logout');
