import { useCallback, useEffect, useState } from "react";
import { HttpError } from "../api/client";

/**
 * Loads data with a loader function and tracks loading / error.
 * `reload()` fetches again (e.g. after deleting something).
 */
export function useLoad<T>(loader: () => Promise<T>, deps: unknown[] = []) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<HttpError | Error | null>(null);
  const [loading, setLoading] = useState(true);

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const run = useCallback(loader, deps);

  const reload = useCallback(() => {
    setLoading(true);
    return run()
      .then((d) => { setData(d); setError(null); })
      .catch((e: Error) => setError(e))
      .finally(() => setLoading(false));
  }, [run]);

  useEffect(() => { void reload(); }, [reload]);

  return { data, error, loading, reload, setData };
}
