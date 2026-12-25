// P-11.7 – Liste tablosu. Geniş ekranda sütunlu, 1024 px altında her satır mobil tasarımdaki gibi alt alta dizilir.
// P-11.8 – kullanıcının kendi satırı
import './DataTable.css';

// name: tablonun CSS adı. Sütun genişliklerini ve dar ekrandaki yerleşimi sayfanın kendi CSS'i bununla verir.
// columns: [{ name: 'quantity', title: 'Adet', number: true, cell: (row) => … }]
//   name hücrenin CSS adıdır (cell-quantity), number sayıları sağa yaslar, titleHidden başlığı sadece ekran okuyucuya verir.
// rowTestid(row): satırın data-testid'si, aynı zamanda React'in key'i. Her satırda farklı olmalı.
// stale: süzgeç değişti, yeni satırlar yolda. isOwn(row): kullanıcının kendi satırı mı, kehribar çizilir.
export default function DataTable({ name, label, columns, rows, rowTestid, stale = false, isOwn = () => false }) {
  // role'ler tablonun kendi anlamını yineler: CSS'te display değişince bazı tarayıcılar onu tablo saymayı bırakır.
  return (
    <div className="data-table-scroll">
      <table role="table" className={`data-table ${name}`} aria-label={label} aria-busy={stale}>
        <thead role="rowgroup">
          <tr role="row">
            {columns.map((column) => (
              <th key={column.name} role="columnheader" scope="col" className={cellClass(column)}>
                {column.titleHidden ? <span className="visually-hidden">{column.title}</span> : column.title}
              </th>
            ))}
          </tr>
        </thead>
        <tbody role="rowgroup">
          {rows.map((row) => (
            <tr
              key={rowTestid(row)}
              role="row"
              className={isOwn(row) ? 'own-row' : undefined}
              data-testid={rowTestid(row)}
            >
              {columns.map((column) => (
                <td key={column.name} role="cell" className={cellClass(column)}>
                  {column.cell(row)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function cellClass({ name, number }) {
  return number ? `cell-${name} cell-number` : `cell-${name}`;
}
