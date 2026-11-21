import { useEffect, useState } from 'react';
import { ApiError } from './api/apiClient';

export function useRetryDelay(error: unknown) {
  const [now, setNow] = useState(Date.now);
  const deadline = error instanceof ApiError && error.status === 429 ? error.retryAt : null;
  useEffect(() => {
    if (deadline === null) return;
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [deadline]);
  return deadline === null ? 0 : Math.max(0, Math.min(
    (error as ApiError).retryAfter ?? 30, Math.ceil((deadline - now) / 1000),
  ));
}
