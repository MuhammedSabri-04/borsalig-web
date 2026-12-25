// P-11.8 – "Koduyla katıl" penceresi (FR-LGE-03, 04, 05, 06)
import { useRef } from 'react';
import { useNavigate } from 'react-router';
import { joinLeague } from '../api/leagues.js';
import { useForm } from '../lib/useForm.js';
import Button from './Button.jsx';
import Dialog from './Dialog.jsx';
import Field from './Field.jsx';
import FormError from './FormError.jsx';
import { useToast } from './Toast.jsx';
import './JoinLeagueDialog.css';

export default function JoinLeagueDialog({ onClose }) {
  const navigate = useNavigate();
  const showToast = useToast();
  const dialog = useRef(null);

  const form = useForm({
    initialValues: { inviteCode: '' },
    validate: ({ inviteCode }) => (inviteCode.trim() ? {} : { inviteCode: 'Davet kodunu yaz' }),
    submit: join,
  });

  // Chrome ikinci Esc'te pencereyi istek sürerken de kapatır. Sonuç o zaman kısa mesajla söylenir, sayfa değişmez.
  async function join({ inviteCode }) {
    try {
      const { id } = await joinLeague(inviteCode);
      showToast('Lige katıldın');
      if (dialog.current) navigate(`/ligler/${id}`);
    } catch (error) {
      if (!dialog.current && error.status !== 401) showToast(error.message);
      throw error;
    }
  }

  return (
    <Dialog ref={dialog} title="Koduyla katıl" busy={form.busy} onClose={onClose} data-testid="league-join-dialog">
      <p>Davet kodunu ligi kuran arkadaşından iste. Sadece başlamamış lige katılabilirsin.</p>
      <form className="join-league" onSubmit={form.onSubmit} noValidate>
        {/* lang: tarayıcı "i" harfini "İ" değil "I" olarak büyütsün */}
        <Field
          label="Davet kodu"
          hint="8 harf ve rakam"
          lang="en"
          autoComplete="off"
          autoCapitalize="characters"
          spellCheck={false}
          data-testid="league-join-code"
          {...form.field('inviteCode')}
        />
        <FormError message={form.formError} testid="league-join-error" />
        <div className="dialog-buttons">
          <Button
            variant="secondary"
            disabled={form.busy}
            data-testid="league-join-cancel"
            onClick={() => dialog.current.close()}
          >
            Vazgeç
          </Button>
          <Button type="submit" busy={form.busy} data-testid="league-join-submit">
            Lige katıl
          </Button>
        </div>
      </form>
    </Dialog>
  );
}
