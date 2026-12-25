// P-11.6 – Emir verilebilen portföyler, seçili olanı ve onun güncel hâli, P-11.7 – sayfalar için bütün portföyler
import { useState } from 'react';
import { getPortfolio, getPortfolios } from '../api/portfolios.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { useApi } from './useApi.js';

// Seçim sekme açık kaldıkça hatırlanır ve ortaktır: Portföy sayfasında seçilen lig, emir formunda da seçili gelir.
const CHOICE_KEY = 'borsalig.portfolio';

// Kişisel portföyle her zaman, lig portföyüyle lig sürerken ve kullanıcı ayrılmamışken emir verilir (FR-PRT-02).
export function canTrade({ leagueId, leagueStatus, leftAt }) {
  return leagueId === null || (leagueStatus === 'ACTIVE' && leftAt === null);
}

export function portfolioName({ leagueName }) {
  return leagueName ?? 'Kişisel portföy';
}

// Portföy ve Emirlerim sayfaları: kullanıcının bütün portföyleri. choose(id) başka portföy seçer.
// Liste dakikada bir okunur: sayfa açıkken başlayan ya da biten lig de görünür.
export function usePortfolioChoice() {
  return useChoice({ interval: 60_000 });
}

// Emir formu: sadece emir verilebilen portföyler. detail: seçili olanın useApi cevabı (nakit, pozisyonlar).
// Liste yenilenmez: form açıkken lig bitseydi seçim kendiliğinden kişisel portföye geçer, emir oradan giderdi.
export function useOrderPortfolio() {
  const choice = useChoice({ filter: canTrade });
  const { selected } = choice;
  const detail = useApi(async () => selected && getPortfolio(selected.id), [selected?.id], { interval: 5_000 });

  return { ...choice, detail };
}

function useChoice({ filter = () => true, interval }) {
  const { can } = useAuth();
  const canRead = can('PORTFOLIO_READ'); // yetkisi olmayanda istek hiç gitmez
  const [choice, setChoice] = useState(() => Number(sessionStorage.getItem(CHOICE_KEY)));

  const list = useApi(async () => (canRead ? (await getPortfolios()).filter(filter) : []), [canRead], { interval });
  const portfolios = list.data ?? [];
  // Hatırlanan portföy listede yoksa (lig silindi, başka kullanıcı girdi) kişisel portföy seçilir.
  const selected =
    portfolios.find(({ id }) => id === choice) ?? portfolios.find(({ leagueId }) => leagueId === null);

  function choose(id) {
    sessionStorage.setItem(CHOICE_KEY, id);
    setChoice(id);
  }

  const { loading, error, reload } = list;
  return { portfolios, selected, choose, loading, error, reload };
}
