// P-11.5 – Sayfa değişince klavye odağını yeni sayfanın içeriğine alır
import { useEffect, useRef } from 'react';
import { useLocation } from 'react-router';

// Basılan bağlantı eski sayfayla birlikte ekrandan gider, odak boşta kalır. Odak içeriğe alınınca klavyede
// sıradaki durak oradan başlar, ekran okuyucu da yeni sayfaya geçildiğini anlar.
export function usePageFocus() {
  const { pathname } = useLocation(); // süzgeçler buna dahil değildir: süzerken odak yerinde kalır
  const previous = useRef(pathname);

  useEffect(() => {
    if (pathname === previous.current) return; // site yeni açıldı
    previous.current = pathname;
    const page = document.querySelector('main');
    // Sayfa odağı kendisi verdiyse (kayıttan sonra şifre alanı) dokunulmaz.
    if (page && !page.contains(document.activeElement)) page.focus({ preventScroll: true });
  }, [pathname]);
}
