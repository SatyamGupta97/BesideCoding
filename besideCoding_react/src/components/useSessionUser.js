// src/components/useSessionUser.js
import { useEffect, useState } from 'react';
import axios from 'axios';
import { API_BASE_URL } from '../Constants';

/**
 * Current session user, re-checked on every route change.
 *
 * The user pages share one layout that stays mounted while navigating, so a check made only
 * once (e.g. on /signin, before logging in) would go stale: after login the app would still
 * think nobody is signed in, and after logout it would still think someone is.
 *
 * `loading` is true until the check for the current path has finished.
 */
const useSessionUser = (pathname) => {
  const [user, setUser] = useState(null);
  const [checkedPath, setCheckedPath] = useState(null);

  useEffect(() => {
    let cancelled = false;
    axios
      .get(API_BASE_URL + 'api/session-user', { withCredentials: true })
      .then((res) => {
        if (!cancelled) setUser(res.data);
      })
      .catch(() => {
        if (!cancelled) setUser(null);
      })
      .finally(() => {
        if (!cancelled) setCheckedPath(pathname);
      });
    return () => {
      cancelled = true;
    };
  }, [pathname]);

  return { user, loading: checkedPath !== pathname };
};

export default useSessionUser;
