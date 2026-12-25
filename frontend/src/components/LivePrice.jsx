// P-11.5 – Listede canlı fiyat: son değişimin yönü ok ve renkle görünür
import { useState } from 'react';
import { formatPrice } from '../lib/format.js';
import './LivePrice.css';

const ARROWS = {
  up: { label: 'Yükseldi', path: 'M7 2l6 10H1z' },
  down: { label: 'Düştü', path: 'M7 12L1 2h12z' },
};

export default function LivePrice({ value }) {
  const [last, setLast] = useState({ value, direction: null });

  // Yeni fiyat geldiyse öncekiyle karşılaştırılır. Fiyat aynı kaldıkça son değişimin yönü durur.
  if (value !== last.value) setLast({ value, direction: value > last.value ? 'up' : 'down' });
  const arrow = ARROWS[last.direction];

  return (
    <span className={`live-price ${last.direction ?? ''}`}>
      <span data-testid="instrument-price">{formatPrice(value)}</span>
      {arrow && (
        <svg role="img" aria-label={arrow.label} width="14" height="14" viewBox="0 0 14 14">
          <path d={arrow.path} fill="currentColor" />
        </svg>
      )}
    </span>
  );
}
