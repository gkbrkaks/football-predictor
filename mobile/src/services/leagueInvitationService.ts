import { api } from './api';
import type { LeagueInvitation } from '../types';

export const leagueInvitationService = {
  send: (leagueId: number, invitedUserIds: number[]) =>
    api.post<LeagueInvitation[]>(`/leagues/${leagueId}/invitations`, { invitedUserIds }),
  incoming: () => api.get<LeagueInvitation[]>('/leagues/invitations/incoming'),
  accept: (invitationId: number) =>
    api.post<LeagueInvitation>(`/leagues/invitations/${invitationId}/accept`),
  reject: (invitationId: number) =>
    api.post(`/leagues/invitations/${invitationId}/reject`),
  cancel: (invitationId: number) =>
    api.post(`/leagues/invitations/${invitationId}/cancel`),
};
