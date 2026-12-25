// P-11.12 – "Takip listesine ekle" penceresi: var olan listeye ya da yeni listeye (FR-WCH-01, 05)
import { useEffect, useRef, useState } from 'react';
import { addToWatchlist, createWatchlist, getWatchlists } from '../api/watchlists.js';
import { useApi } from '../lib/useApi.js';
import { useForm } from '../lib/useForm.js';
import { watchlistNameError } from '../lib/watchlistRules.js';
import Dialog from './Dialog.jsx';
import Field from './Field.jsx';
import Form from './Form.jsx';
import RadioGroup from './RadioGroup.jsx';
import { SectionBody } from './Section.jsx';
import { useToast } from './Toast.jsx';

const NEW = 'new';

export default function WatchlistPicker({ instrument, onClose }) {
  const dialog = useRef(null);
  const [busy, setBusy] = useState(false);
  const watchlists = useApi(getWatchlists);

  return (
    <Dialog
      ref={dialog}
      title="Takip listesine ekle"
      busy={busy}
      onClose={onClose}
      data-testid="watchlist-pick-dialog"
    >
      <p>
        {instrument.symbol}, {instrument.name}
      </p>
      <SectionBody source={watchlists} rows={3} testid="watchlist-pick">
        {(lists) => (
          <PickForm
            instrument={instrument}
            lists={lists}
            onReload={watchlists.reload}
            onBusy={setBusy}
            onClose={() => dialog.current?.close()}
          />
        )}
      </SectionBody>
    </Dialog>
  );
}

function PickForm({ instrument, lists, onReload, onBusy, onClose }) {
  const showToast = useToast();
  const element = useRef(null);
  const [picked, setPicked] = useState(null);

  const options = [
    ...lists.map(({ id, name, items }) => {
      const included = items.some(({ instrumentId }) => instrumentId === instrument.id);
      return {
        value: String(id),
        text: name,
        note: included ? 'Bu listede var' : countText(items.length),
        disabled: included,
        testid: `watchlist-pick-${id}`,
      };
    }),
    { value: NEW, text: 'Yeni liste', testid: 'watchlist-pick-new' },
  ];
  // Seçilen liste bu arada silinmiş ya da dolmuş olabilir, o zaman uygun olan ilk seçeneğe dönülür.
  const available = options.filter(({ disabled }) => !disabled);
  const choice = (available.find(({ value }) => value === picked) ?? available[0]).value;

  const form = useForm({
    initialValues: { name: '' },
    validate: ({ name }) => (choice === NEW ? { name: watchlistNameError(name) } : {}),
    submit: async ({ name }) => {
      let listId = choice;
      onBusy(true);
      try {
        if (choice === NEW) listId = (await createWatchlist(name.trim())).id;
        const list = await addToWatchlist(listId, instrument.id);
        onClose();
        showToast(`${instrument.symbol}, ${list.name} listesine eklendi`);
      } catch (error) {
        await onReload();
        // Yeni liste açıldı ama ekleme yarım kaldıysa o seçili gelir: yeniden basınca ikinci liste açılmaz.
        setPicked(String(listId));
        throw error;
      } finally {
        onBusy(false);
      }
    },
    errorFields: choice === NEW ? { 409: 'name' } : {}, // bu adla listen var
  });

  // Pencere açılınca listeler henüz okunmamıştı, odağı form gelince kendisi alır.
  useEffect(() => {
    element.current.querySelector('input:checked, input[type="text"]').focus();
  }, []);

  return (
    <Form
      ref={element}
      form={form}
      submitText={choice === NEW ? 'Oluştur ve ekle' : 'Listeye ekle'}
      onCancel={onClose}
      testid="watchlist-pick"
    >
      {lists.length > 0 && (
        <RadioGroup
          legend="Hangi listeye?"
          name="list"
          options={options}
          value={choice}
          onChange={(event) => {
            form.clearErrors();
            setPicked(event.target.value);
          }}
        />
      )}
      {choice === NEW && (
        <Field
          label="Liste adı"
          hint={lists.length === 0 ? 'Henüz listen yok, ilki bu olur.' : undefined}
          autoComplete="off"
          data-testid="watchlist-pick-name"
          {...form.field('name')}
        />
      )}
    </Form>
  );
}

function countText(count) {
  return count === 0 ? 'Boş liste' : `${count} varlık`;
}
