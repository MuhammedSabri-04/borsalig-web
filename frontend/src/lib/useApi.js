// P-11.2 – Sayfa verisi: yükleniyor, veri, hata, yeniden okuma ve periyodik yenileme
import { useCallback, useEffect, useRef, useState } from 'react';

// Kullanım:
//   const { data, error, loading, reload } = useApi(() => getInstrument(id), [id], { interval: 5000 });
// deps içindeki bir değer değişince veri baştan okunur.
// keepPrevious: yeni cevap gelene kadar eski veri ekranda kalır ve stale true olur. Süzgeç değişince liste
// bir an boşalıp dolmaz.
export function useApi(load, deps = [], { interval, keepPrevious = false } = {}) {
  const key = JSON.stringify(deps);
  const [state, setState] = useState({ key });
  const lastRequest = useRef(0);

  // load her çizimde yeni bir fonksiyondur, okuma her zaman en sonuncusunu kullanır.
  const latestLoad = useRef(load);
  useEffect(() => {
    latestLoad.current = load;
  });

  const read = useCallback(async () => {
    lastRequest.current += 1;
    const thisRequest = lastRequest.current;

    let result;
    try {
      result = { data: await latestLoad.current(), error: undefined };
    } catch (error) {
      result = { error };
    }

    // Arkadan yeni bir istek çıktıysa bu cevap eskidir: yavaş gelen "A" araması "AB" sonucunun üstüne yazmasın.
    if (thisRequest !== lastRequest.current) return;
    // Hatada data yazılmaz, eldeki veri ekranda kalır. deps değiştiyse eski veri taşınmaz.
    setState((current) => ({ ...(current.key === key && current), ...result, key }));
  }, [key]);

  useEffect(() => {
    let timer;
    let stopped = false;

    // Önce cevap beklenir, sonra süre sayılır: yavaş sunucuda istekler üst üste binmez.
    async function run() {
      await read();
      clearTimeout(timer);
      if (interval && !stopped && !document.hidden) timer = setTimeout(run, interval);
    }

    // Sekme gizliyken okunmaz, görünür olunca hemen bir kez okunur.
    function onVisibilityChange() {
      clearTimeout(timer);
      if (!document.hidden) run();
    }

    run();
    if (interval) document.addEventListener('visibilitychange', onVisibilityChange);

    return () => {
      stopped = true;
      lastRequest.current += 1; // yoldaki cevap artık yok sayılır
      clearTimeout(timer);
      document.removeEventListener('visibilitychange', onVisibilityChange);
    };
  }, [read, interval]);

  // "Tekrar dene" ve işlem sonrası yenileme. Ekranda veri yoksa hata yerine yeniden "yükleniyor" görünür.
  const reload = useCallback(() => {
    setState((current) => (current.data === undefined ? { key } : current));
    return read();
  }, [key, read]);

  const stale = state.key !== key;
  const data = stale && !keepPrevious ? undefined : state.data;
  const error = stale ? undefined : state.error;
  return { data, error, loading: data === undefined && !error, stale: stale && data !== undefined, reload };
}
