// P-11.7 – Portföy ve Emirlerim sayfalarının başlığındaki portföy seçimi
import { label } from '../lib/labels.js';
import { portfolioName } from '../lib/usePortfolioChoice.js';
import Select from './Select.jsx';
import './PortfolioSelect.css';

// usePortfolioChoice'un cevabını alır.
export default function PortfolioSelect({ portfolios, selected, choose, error }) {
  if (!selected && error) return null; // liste okunamadı, hatayı sayfa yazar

  return (
    <div className="portfolio-select">
      <Select
        label="Portföy"
        options={portfolios.map((portfolio) => ({ value: portfolio.id, text: optionText(portfolio) }))}
        value={selected?.id}
        onChange={(event) => choose(Number(event.target.value))}
        data-testid="portfolio-select"
      />
    </div>
  );
}

// "Kişisel portföy" · "Ofis Ligi (Devam ediyor)" · "Yaz Ligi (Ayrıldın)"
function optionText(portfolio) {
  const name = portfolioName(portfolio);
  if (portfolio.leagueId === null) return name;
  return `${name} (${portfolio.leftAt ? 'Ayrıldın' : label('leagueStatus', portfolio.leagueStatus)})`;
}
