// P-11.5 – Sekmeler: birkaç seçenekten biri seçilir, P-11.12 – yana kayan sekmelerde seçili olan görünür kalır
import { useEffect, useRef } from 'react';
import './Tabs.css';

// options: [{ value: 'BIST', text: 'BIST', note: 'Açık', testid: 'market-tab-BIST' }], note isteğe bağlı
// look: 'line' seçilenin altı çizili (listelerin üstünde), 'box' çerçeveli ve dolu (grafiğin yanında)
export default function Tabs({ label, options, value, onChange, look = 'line' }) {
  const bar = useRef(null);

  // scrollIntoView sayfayı da aşağı yukarı kaydırabilirdi, burada sadece sekmeler kayar.
  useEffect(() => {
    const selected = bar.current.querySelector('[aria-pressed="true"]')?.getBoundingClientRect();
    if (!selected) return;
    const { left, right } = bar.current.getBoundingClientRect();
    if (selected.left < left) bar.current.scrollLeft -= left - selected.left;
    else if (selected.right > right) bar.current.scrollLeft += selected.right - right;
  }, [value, options.length]);

  return (
    <div className={`tabs tabs-${look}`} role="group" aria-label={label} ref={bar}>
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
