// P-11.8 – Alt alta ad–değer satırları: <Facts><Fact name="Sektör" testid="…">Enerji</Fact></Facts>
import './Facts.css';

export default function Facts({ children }) {
  return <dl className="facts">{children}</dl>;
}

export function Fact({ name, testid, children }) {
  return (
    <div>
      <dt>{name}</dt>
      <dd data-testid={testid}>{children}</dd>
    </div>
  );
}
