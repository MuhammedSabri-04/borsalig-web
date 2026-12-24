// P-11.2 – Ligler, üyelik ve sıralama (FR-LGE-01…14)
import { request } from './client.js';

// query: { scope: 'mine' | 'all', page, size }
export const getLeagues = (query) => request('GET', '/leagues', { query });

export const getLeague = (id) => request('GET', `/leagues/${id}`);

// league: { name, startingBalance, startAt, endAt, marketCodes }
export const createLeague = (league) => request('POST', '/leagues', { body: league });

export const updateLeague = (id, league) => request('PUT', `/leagues/${id}`, { body: league });

export const deleteLeague = (id) => request('DELETE', `/leagues/${id}`);

export const joinLeague = (inviteCode) => request('POST', '/leagues/join', { body: { inviteCode } });

export const leaveLeague = (id) => request('POST', `/leagues/${id}/leave`);

export const removeMember = (id, userId) => request('DELETE', `/leagues/${id}/members/${userId}`);

export const getRanking = (id) => request('GET', `/leagues/${id}/ranking`);
