// P-11.5 – Arama kutusu: yazma durunca arar
import { useEffect, useRef, useState } from 'react';
import Icon from './Icon.jsx';
import './SearchField.css';

const WAIT_MS = 300;

// value: geçerli arama (adres çubuğundaki). onSearch(metin): kullanıcı yazmayı bırakınca çağrılır.
export default function SearchField({ label, value, onSearch, ...input }) {
  const [text, setText] = useState(value);
  const searched = useRef(value); // bu kutudan çıkan son arama

  // onSearch her çizimde yeni bir fonksiyondur, süre dolunca en sonuncusu çağrılır.
  const latestOnSearch = useRef(onSearch);
  useEffect(() => {
    latestOnSearch.current = onSearch;
  });

  // Arama dışarıdan değiştiyse (geri tuşu, "Süzgeçleri temizle") kutu da onu gösterir. Kendi aramasının
  // geri gelmesi yok sayılır: bu arada yazılan harfler silinmesin.
  useEffect(() => {
    if (value === searched.current) return;
    searched.current = value;
    setText(value);
  }, [value]);

  useEffect(() => {
    const next = text.trim();
    if (next === searched.current) return undefined;
    const timer = setTimeout(() => {
      searched.current = next;
      latestOnSearch.current(next);
    }, WAIT_MS);
    return () => clearTimeout(timer);
  }, [text]);

  return (
    <div className="search-field">
      <Icon name="search" />
      <input
        type="search"
        aria-label={label}
        placeholder={label}
        autoComplete="off"
        value={text}
        onChange={(event) => setText(event.target.value)}
        {...input}
      />
    </div>
  );
}
