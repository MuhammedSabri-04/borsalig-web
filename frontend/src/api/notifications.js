// P-11.12 – Bildirimler (FR-NTF-01…04)
import { request } from './client.js';

// query: { page, size }
export const getNotifications = (query) => request('GET', '/notifications', { query });

// { count }
export const getUnreadCount = () => request('GET', '/notifications/unread-count');

export const markNotificationRead = (id) => request('PUT', `/notifications/${id}/read`);

export const markAllNotificationsRead = () => request('PUT', '/notifications/read-all');
