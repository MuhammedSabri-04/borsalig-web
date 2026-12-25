// P-11.10 – Yönetim: kullanıcılar, roller ve yetkiler (FR-USR-01…07, FR-ROLE-01, 02, 03)
import { request } from './client.js';

// filter: { q, role, page, size }
export const getUsers = (filter) => request('GET', '/admin/users', { query: filter });

export const getUser = (id) => request('GET', `/admin/users/${id}`);

// user: { displayName, email, password, role }
export const createUser = (user) => request('POST', '/admin/users', { body: user });

export const changeUserRole = (id, role) => request('PUT', `/admin/users/${id}/role`, { body: { role } });

export const setUserActive = (id, active) => request('PUT', `/admin/users/${id}/active`, { body: { active } });

export const deleteUser = (id) => request('DELETE', `/admin/users/${id}`);

export const getRoles = () => request('GET', '/admin/roles');

export const getPermissions = () => request('GET', '/admin/permissions');

// permissions rolün yeni listesinin tamamıdır, listede olmayan kod rolden çıkar.
export const updateRolePermissions = (id, permissions) =>
  request('PUT', `/admin/roles/${id}/permissions`, { body: { permissions } });
