// P-11.10 – Formdan geri dönme (lig ve kullanıcı formu)
import { useLocation, useNavigate } from 'react-router';

// Forma sitenin içinden gelindiyse (state: { canGoBack: true }) geldiği sayfaya döner: liste aynı süzgeçlerle ve aynı
// yerde açılır. Adresi elle yazılmışsa fallback açılır.
export function useGoBack(fallback) {
  const navigate = useNavigate();
  const { state } = useLocation();

  return () => (state?.canGoBack ? navigate(-1) : navigate(fallback, { replace: true }));
}
