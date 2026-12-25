// P-11.5 – Gösterilecek kayıt yokken: ne olduğu ve buradan nereye gidileceği
import './EmptyState.css';

export default function EmptyState({ title, children }) {
  return (
    <div className="empty-state" data-testid="empty-state">
      <h2>{title}</h2>
      {children}
    </div>
  );
}
