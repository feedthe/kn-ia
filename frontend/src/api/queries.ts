import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from './client';
import type { ApplicationStatus, CreateApplicationRequest, DecisionRequest } from './types';

// React Query hooks: caching, loading/error state and cache invalidation in one place.

export const PAGE_SIZE = 10;

export function useCatalog() {
  return useQuery({ queryKey: ['catalog'], queryFn: api.catalog, staleTime: Infinity });
}

export function useApplications(status: ApplicationStatus | undefined, page: number) {
  return useQuery({
    queryKey: ['applications', { status, page }],
    queryFn: () => api.listApplications({ status, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData, // keep the old page on screen while the next one loads
  });
}

export function useApplication(id: number) {
  return useQuery({ queryKey: ['application', id], queryFn: () => api.getApplication(id) });
}

export function useCreateApplication() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateApplicationRequest) => api.createApplication(body),
    onSuccess: (created) => {
      queryClient.setQueryData(['application', created.id], created);
      return queryClient.invalidateQueries({ queryKey: ['applications'] });
    },
  });
}

export function useDecide(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: DecisionRequest) => api.decide(id, body),
    onSuccess: (updated) => {
      queryClient.setQueryData(['application', id], updated);
      return queryClient.invalidateQueries({ queryKey: ['applications'] });
    },
    // On 409 (someone else finalized it first) reload, so the user sees the current state.
    onError: () => queryClient.invalidateQueries({ queryKey: ['application', id] }),
  });
}
