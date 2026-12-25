// P-11.6 – Emir verilebilen portföyler, seçili olanı ve onun güncel hâli
import { useState } from 'react';
import { getPortfolio, getPortfolios } from '../api/portfolios.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { useApi } from './useApi.js';

// Seçim sekme açık kaldıkça hatırlanır: lig portföyüyle işlem yapan her varlıkta yeniden seçmek zorunda kalmaz.
const CHOICE_KEY = 'borsalig.portfolio';

// Kişisel portföyle her zaman, lig portföyüyle lig sürerken ve kullanıcı ayrılmamışken emir verilir (FR-PRT-02).
function canTrade({ leagueId, leagueStatus, leftAt }) {
  return leagueId === null || (leagueStatus === 'ACTIVE' && leftAt === null);
}

export function portfolioName({ leagueName }) {
  return leagueName ?? 'Kişisel portföy';
}

// detail: seçili portföyün useApi cevabı (nakit, pozisyonlar). choose(id): başka portföy seçer.
export function usePortfolioChoice() {
  const { can } = useAuth();
  const canRead = can('PORTFOLIO_READ'); // yetkisi olmayanda istek hiç gitmez
  const [choice, setChoice] = useState(() => Number(sessionStorage.getItem(CHOICE_KEY)));

  const list = useApi(async () => (canRead ? (await getPortfolios()).filter(canTrade) : []), [canRead]);
  const portfolios = list.data ?? [];
  // Hatırlanan portföy artık listede yoksa (lig bitti, başka kullanıcı girdi) kişisel portföy seçilir.
  const selected =
    portfolios.find(({ id }) => id === choice) ?? portfolios.find(({ leagueId }) => leagueId === null);

  const detail = useApi(async () => selected && getPortfolio(selected.id), [selected?.id], { interval: 5_000 });

  function choose(id) {
    sessionStorage.setItem(CHOICE_KEY, id);
    setChoice(id);
  }

  const { loading, error, reload } = list;
  return { portfolios, selected, choose, detail, loading, error, reload };
}
