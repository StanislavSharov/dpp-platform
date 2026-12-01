import { z } from 'zod';

const storageKey = (userId: string, organizationId: string) => `dpp:bulk-import:last-accepted:${JSON.stringify([userId, organizationId])}`;

export function recentImportJob(userId: string, organizationId: string): string | null {
  try {
    const id = localStorage.getItem(storageKey(userId, organizationId));
    return z.uuid().safeParse(id).success ? id : null;
  } catch { return null; }
}

export function rememberImportJob(userId: string, organizationId: string, id: string): boolean {
  try {
    if (!z.uuid().safeParse(id).success) return false;
    localStorage.setItem(storageKey(userId, organizationId), id);
    return true;
  } catch { return false; }
}
