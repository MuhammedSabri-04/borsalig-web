// P-11.2 – Kullanıcının kendi hesabı (FR-AUTH-12, 13, 14)
import { request } from './client.js';

export const getMe = () => request('GET', '/users/me');

export const updateMe = (displayName) => request('PUT', '/users/me', { body: { displayName } });

export const changePassword = (oldPassword, newPassword) =>
  request('PUT', '/users/me/password', { body: { oldPassword, newPassword } });
