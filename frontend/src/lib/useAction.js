// P-11.12 – Formu ve onayı olmayan, tek düğmelik işlem: sürerken yeniden başlamaz, hatası kısa mesajla söylenir
import { useState } from 'react';
import { ApiException } from '../api/client.js';
import { useToast } from '../components/Toast.jsx';

// const { busy, run } = useAction(async (id) => { await sil(id); });
export function useAction(action) {
  const showToast = useToast();
  const [busy, setBusy] = useState(false);

  async function run(...args) {
    if (busy) return;
    setBusy(true);
    try {
      await action(...args);
    } catch (error) {
      if (!(error instanceof ApiException)) throw error;
      if (error.status !== 401) showToast(error.message); // 401'de giriş sayfası nedenini yazar
    } finally {
      setBusy(false);
    }
  }

  return { busy, run };
}
