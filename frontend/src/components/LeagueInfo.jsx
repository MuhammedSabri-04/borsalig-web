// P-11.8 – Lig bilgisi, davet kodu, üyeler ve ligdeki işlemler (FR-LGE-07, 09, 11, 21, 22, 23)
import { useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { deleteLeague, leaveLeague, removeMember } from '../api/leagues.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { formatDateTime, formatMoney, formatQuantity } from '../lib/format.js';
import { label } from '../lib/labels.js';
import Button from './Button.jsx';
import ConfirmDialog from './ConfirmDialog.jsx';
import Facts, { Fact } from './Facts.jsx';
import Icon from './Icon.jsx';
import TextButton from './TextButton.jsx';
import { useToast } from './Toast.jsx';
import './LeagueInfo.css';

// onChange(): lig yeniden okunur. Üye çıkınca davet kodu da değişir.
export default function LeagueInfo({ league, onChange }) {
  const { can } = useAuth();
  const [question, setQuestion] = useState(null); // sorulan onay penceresi
  const section = useRef(null);
  const pending = league.status === 'PENDING';
  const canManage = league.myRole === 'OWNER' && pending && can('LEAGUE_CREATE');
  const canLeave =
    league.myRole === 'MEMBER' && !league.leftAt && league.status !== 'FINISHED' && can('LEAGUE_JOIN');

  const questions = useQuestions(league, onChange);
  const inviteCode = league.inviteCode && <InviteCode code={league.inviteCode} pending={pending} />;

  return (
    <div className="league-info" ref={section} tabIndex={-1}>
      <div>
        {/* Lig başlayana kadar en gerekli şey koddur, sonra işe yaramaz ve bilgilerin altına iner. */}
        {pending && inviteCode}
        <LeagueFacts league={league} />
        {!pending && inviteCode}
        {canManage && (
          <div className="league-actions">
            <Link
              className="button button-primary"
              to={`/ligler/${league.id}/duzenle`}
              state={{ canGoBack: true }}
              data-testid="league-edit"
            >
              Düzenle
            </Link>
            <Button variant="danger" data-testid="league-delete" onClick={() => setQuestion(questions.remove)}>
              Ligi sil
            </Button>
          </div>
        )}
        {canLeave && (
          <div className="league-actions">
            <Button variant="danger" data-testid="league-leave" onClick={() => setQuestion(questions.leave)}>
              Ligden ayrıl
            </Button>
          </div>
        )}
      </div>
      <Members league={league} onRemove={canManage && ((member) => setQuestion(questions.removeMember(member)))} />
      {question && (
        <ConfirmDialog
          title={question.title}
          confirmText={question.confirmText}
          doneText={question.doneText}
          onConfirm={question.onConfirm}
          onClose={() => setQuestion(null)}
          fallbackFocus={section} // işlemden sonra basılan düğme sayfadan kalkar
        >
          <p>{question.text}</p>
        </ConfirmDialog>
      )}
    </div>
  );
}

// Onay pencerelerinin metinleri ve yaptıkları iş
function useQuestions({ id, name, status, memberCount }, onChange) {
  const navigate = useNavigate();

  // Hata olsa da lig yeniden okunur: bu arada başlamış ya da üye kendisi ayrılmış olabilir.
  async function change(action) {
    try {
      await action();
    } finally {
      await onChange();
    }
  }

  return {
    remove: {
      title: 'Lig silinsin mi?',
      text: `${name} ve ${formatQuantity(memberCount)} üyenin bu ligdeki portföyü silinir. Geri alınamaz.`,
      confirmText: 'Ligi sil',
      doneText: 'Lig silindi',
      onConfirm: async () => {
        await deleteLeague(id);
        navigate('/ligler', { replace: true }); // geri tuşu silinen lige dönmesin
      },
    },
    leave: {
      title: 'Ligden ayrılınsın mı?',
      text:
        status === 'PENDING'
          ? 'Bu ligdeki portföyün silinir. Lig başlamadan davet koduyla yeniden katılabilirsin.'
          : 'Sıralamadan çıkarsın, bekleyen emirlerin iptal edilir ve bu lige yeniden katılamazsın. Portföyünü ve işlemlerini görmeye devam edersin.',
      confirmText: 'Ligden ayrıl',
      doneText: 'Ligden ayrıldın',
      onConfirm: () => change(() => leaveLeague(id)),
    },
    removeMember: ({ userId, displayName }) => ({
      title: `${displayName} çıkarılsın mı?`,
      text: 'Bu ligdeki portföyü silinir. Eski kodla geri giremesin diye davet kodu yenilenir.',
      confirmText: 'Üyeyi çıkar',
      doneText: 'Üye çıkarıldı, davet kodu yenilendi',
      onConfirm: () => change(() => removeMember(id, userId)),
    }),
  };
}

function InviteCode({ code, pending }) {
  const showToast = useToast();

  async function copy() {
    try {
      await navigator.clipboard.writeText(code);
      showToast('Davet kodu kopyalandı');
    } catch {
      // Tarayıcı izin vermedi ya da site https değil
      showToast('Kopyalanamadı, kodu seçip kendin kopyala');
    }
  }

  return (
    <div className="invite-code">
      <p>
        Davet kodu
        <strong data-testid="league-invite-code">{code}</strong>
      </p>
      <Button variant="secondary" data-testid="league-invite-copy" onClick={copy}>
        <Icon name="copy" size={20} />
        Kopyala
      </Button>
      <p className="invite-code-note">
        {pending ? 'Arkadaşların lig başlayana kadar bu kodla katılabilir.' : 'Lig başladı, bu kodla artık katılınamaz.'}
      </p>
    </div>
  );
}

function LeagueFacts({ league }) {
  return (
    <Facts>
      <Fact name="Başlangıç" testid="league-start">
        {formatDateTime(league.startAt)}
      </Fact>
      <Fact name="Bitiş" testid="league-end">
        {formatDateTime(league.endAt)}
      </Fact>
      <Fact name="Başlangıç bakiyesi" testid="league-starting-balance">
        {formatMoney(league.startingBalance)}
      </Fact>
      <Fact name="Piyasalar" testid="league-markets">
        {league.markets.map(({ code }) => code).join(', ')}
      </Fact>
      <Fact name="Kurucu" testid="league-owner">
        {league.ownerName}
      </Fact>
      {league.leftAt && (
        <Fact name="Ligden ayrıldın" testid="league-left-at">
          {formatDateTime(league.leftAt)}
        </Fact>
      )}
    </Facts>
  );
}

// onRemove(member): sadece ligi yönetebilende verilir.
function Members({ league, onRemove }) {
  const { user } = useAuth();

  return (
    <section className="members">
      <h2 data-testid="league-member-count">{formatQuantity(league.memberCount)} üye</h2>
      <ul>
        {league.members.map((member) => (
          <li key={member.userId} data-testid={`member-row-${member.userId}`}>
            <span>{member.userId === user.id ? 'Sen' : member.displayName}</span>
            {member.role === 'OWNER' && <span className="members-role">{label('leagueRole', member.role)}</span>}
            {member.role !== 'OWNER' && onRemove && (
              <TextButton
                danger
                aria-label={`${member.displayName} adlı üyeyi çıkar`}
                data-testid={`member-remove-${member.userId}`}
                onClick={() => onRemove(member)}
              >
                Çıkar
              </TextButton>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
