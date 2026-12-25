// P-11.12 – Yeni takip listesi ve yeniden adlandırma (FR-WCH-01, 03)
import { useRef } from 'react';
import { createWatchlist, renameWatchlist } from '../api/watchlists.js';
import { useForm } from '../lib/useForm.js';
import { watchlistNameError } from '../lib/watchlistRules.js';
import Dialog from './Dialog.jsx';
import Field from './Field.jsx';
import Form from './Form.jsx';
import { useToast } from './Toast.jsx';

// watchlist: { id, name }, yeni listede boş nesne. onSaved(liste): sayfa listeleri yeniden okur.
export default function WatchlistDialog({ watchlist, onSaved, onClose }) {
  const showToast = useToast();
  const dialog = useRef(null);
  const renaming = Boolean(watchlist.id);

  const form = useForm({
    initialValues: { name: watchlist.name ?? '' },
    validate: ({ name }) => ({ name: watchlistNameError(name) }),
    submit: async ({ name }) => {
      await onSaved(await (renaming ? renameWatchlist(watchlist.id, name.trim()) : createWatchlist(name.trim())));
      dialog.current?.close();
      showToast(renaming ? 'Liste adı değiştirildi' : 'Liste oluşturuldu');
    },
    errorFields: { 409: 'name' }, // bu adla listen var
  });

  return (
    <Dialog
      ref={dialog}
      title={renaming ? 'Listeyi yeniden adlandır' : 'Yeni liste'}
      busy={form.busy}
      onClose={onClose}
      data-testid="watchlist-dialog"
    >
      <Form
        form={form}
        submitText={renaming ? 'Kaydet' : 'Liste oluştur'}
        onCancel={() => dialog.current.close()}
        testid="watchlist-form"
      >
        <Field label="Liste adı" autoComplete="off" data-testid="watchlist-form-name" {...form.field('name')} />
      </Form>
    </Dialog>
  );
}
