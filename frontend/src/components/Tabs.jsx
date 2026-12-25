// P-11.5 – Sekmeler: birkaç seçenekten biri seçilir
import './Tabs.css';

// options: [{ value: 'BIST', text: 'BIST', note: 'Açık', testid: 'market-tab-BIST' }], note isteğe bağlı
// look: 'line' seçilenin altı çizili (listelerin üstünde), 'box' çerçeveli ve dolu (grafiğin yanında)
export default function Tabs({ label, options, value, onChange, look = 'line' }) {
  return (
    <div className={`tabs tabs-${look}`} role="group" aria-label={label}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          aria-pressed={option.value === value}
          data-testid={option.testid}
          onClick={() => option.value !== value && onChange(option.value)}
        >
          {option.text}
          {option.note && <span>{option.note}</span>}
        </button>
      ))}
    </div>
  );
}
