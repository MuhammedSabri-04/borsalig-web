// P-11.12 – Bildirimler (FR-NTF-01…04), P-11.13 – silme (FR-NTF-07, 08)
import { request } from './client.js';

// query: { page, size }
export const getNotifications = (query) => request('GET', '/notifications', { query });

// { count }
export const getUnreadCount = () => request('GET', '/notifications/unread-count');

export const markNotificationRead = (id) => request('PUT', `/notifications/${id}/read`);

export const markAllNotificationsRead = () => request('PUT', '/notifications/read-all');

export const deleteNotification = (id) => request('DELETE', `/notifications/${id}`);

// Okunmuşların hepsi, okunmamışlar kalır
export const deleteReadNotifications = () => request('DELETE', '/notifications/read');
