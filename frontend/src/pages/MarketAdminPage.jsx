// P-11.11 – Piyasa yönetimi: varlıklar, piyasalar ve sektörler, piyasa olayı, duyurular. Her sekmenin kendi kodu var.
import { useAuth } from '../auth/AuthContext.jsx';
import AnnouncementAdmin from '../components/AnnouncementAdmin.jsx';
import InstrumentAdmin from '../components/InstrumentAdmin.jsx';
import MarketAdmin from '../components/MarketAdmin.jsx';
import MarketEvent from '../components/MarketEvent.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Tabs from '../components/Tabs.jsx';
import { MARKET_ADMIN_TABS } from '../lib/marketAdminTabs.js';
import { useListParams } from '../lib/useListParams.js';
import './MarketAdminPage.css';

const CONTENT = {
  instruments: InstrumentAdmin,
  markets: MarketAdmin,
  event: MarketEvent,
  announcements: AnnouncementAdmin,
};

export default function MarketAdminPage() {
  const { can } = useAuth();
  const { params, setFilters } = useListParams();
  const tabs = MARKET_ADMIN_TABS.filter(({ permission }) => can(permission));
  const { value } = tabs.find((tab) => tab.value === params.get('tab')) ?? tabs[0];
  const Content = CONTENT[value];

  return (
    <>
      <PageHeader title="Piyasa yönetimi" />
      <Tabs
        label="Bölüm"
        options={tabs.map((tab) => ({ ...tab, testid: `admin-tab-${tab.value}` }))}
        value={value}
        onChange={(tab) => setFilters({ tab })}
      />
      <Content key={value} />
    </>
  );
}
