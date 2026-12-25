// P-11.5 – Açılır seçim kutusu. Tarayıcının kendi listesi kullanılır: telefonda da klavyede de alışıldığı gibi çalışır.
import Icon from './Icon.jsx';
import './Select.css';

// label: ekranda yazmayan ad. Görünen etiket gerekiyorsa <Field options={…}> kullanılır.
// options: [{ value: 3, text: 'Enerji' }]
export default function Select({ label, options, ...select }) {
  return (
    <div className="select">
      <select aria-label={label} {...select}>
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.text}
          </option>
        ))}
      </select>
      <Icon name="chevronDown" size={20} />
    </div>
  );
}
