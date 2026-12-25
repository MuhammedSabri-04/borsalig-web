// P-11.7 – Listenin süzgeçleri ve sayfası. State'te değil adreste durur: sayfa yenilenince ve geri tuşunda kaybolmaz.
import { useSearchParams } from 'react-router';

// Adres elle de yazılabilir: 1, 2, 3… dışındaki değer yok sayılır, backend'e hatalı istek gitmez.
export function positiveNumber(text) {
  return /^[1-9]\d{0,5}$/.test(text) ? Number(text) : undefined;
}

export function useListParams() {
  const [params, setParams] = useSearchParams();
  const page = positiveNumber(params.get('page')) ?? 1;

  // Süzgeç değişince ilk sayfaya dönülür. Boş değer süzgeci kaldırır.
  function changeFilter(name, value, options) {
    // params yerine adresin o anki hâli: arka arkaya iki değişiklik birbirini ezmesin.
    const next = new URLSearchParams(window.location.search);
    next.delete('page');
    if (value) next.set(name, value);
    else next.delete(name);
    setParams(next, { preventScrollReset: true, ...options });
  }

  // Bütün süzgeçler ve sayfa kalkar, sadece verilenler yazılır: setFilters({ tab: 'trades' })
  function setFilters(filters) {
    setParams(filters, { preventScrollReset: true });
  }

  function goToPage(number, options) {
    const next = new URLSearchParams(window.location.search);
    if (number > 1) next.set('page', number);
    else next.delete('page');
    setParams(next, options);
  }

  return { params, page, changeFilter, setFilters, goToPage };
}
