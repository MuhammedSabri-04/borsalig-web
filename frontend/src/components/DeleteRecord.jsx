// P-11.11 – Düzenleme sayfasının altındaki silme: ne zaman silinebildiği, düğmesi ve onayı
import { useState } from 'react';
import Button from './Button.jsx';
import ConfirmDialog from './ConfirmDialog.jsx';
import './DeleteRecord.css';

// text: "Varlığı sil". note: düğmenin üstünde. question ve warning: onay penceresinin sorusu ve metni.
// onDelete(): siler ve sayfadan çıkar. Hata olursa backend'in mesajı pencerede görünür.
export default function DeleteRecord({ text, note, question, warning, doneText, onDelete }) {
  const [asking, setAsking] = useState(false);

  return (
    <div className="delete-record">
      <p>{note}</p>
      <Button variant="danger" data-testid="record-delete" onClick={() => setAsking(true)}>
        {text}
      </Button>
      {asking && (
        <ConfirmDialog
          title={question}
          confirmText={text}
          doneText={doneText}
          onConfirm={onDelete}
          onClose={() => setAsking(false)}
        >
          <p>{warning}</p>
        </ConfirmDialog>
      )}
    </div>
  );
}
