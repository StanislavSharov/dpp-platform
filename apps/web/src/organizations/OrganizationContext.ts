import { createContext } from 'react';
import type { Organization } from './organizationApi';

export type OrganizationContextValue = {
  organizations: Organization[];
  activeOrganization: Organization | null;
  selectOrganization: (id: string) => boolean;
  isPending: boolean;
  isFetching: boolean;
  error: unknown;
  reload: () => void;
};
export const OrganizationContext = createContext<OrganizationContextValue | undefined>(undefined);
