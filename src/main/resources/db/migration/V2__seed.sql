-- P-4.4 – Başlangıç verisi: roller, yetkiler, rol-yetki eşlemesi, piyasalar, sektörler, örnek varlıklar
-- Kaynak: borsalig-mobile docs/prompts/04-database-design.md §8.
-- id'ler elle yazılmaz, FK'lar koda göre alt sorguyla bağlanır.
-- Test kullanıcıları burada yok: şifreleri ortam değişkeninden geldiği için ci profilinde açılışta oluşturulur (NFR-TST-06).

-- Roller (S9)
INSERT INTO roles (name) VALUES
    ('ADMIN'),
    ('MARKET_MANAGER'),
    ('INVESTOR'),
    ('VIEWER');

-- 22 yetki kodu (FR-ROLE-02)
INSERT INTO permissions (code, description) VALUES
    ('USER_READ',            'Kullanıcıları listeleme ve görüntüleme'),
    ('USER_CREATE',          'Kullanıcı oluşturma'),
    ('USER_UPDATE',          'Kullanıcının rolünü ve aktifliğini değiştirme'),
    ('USER_DELETE',          'Kullanıcı silme'),
    ('ROLE_MANAGE',          'Rollerin yetki listesini yönetme'),
    ('MARKET_MANAGE',        'Piyasa ve sektör ekleme, düzenleme, silme'),
    ('INSTRUMENT_CREATE',    'Varlık ekleme'),
    ('INSTRUMENT_UPDATE',    'Varlık düzenleme'),
    ('INSTRUMENT_DELETE',    'Varlık silme'),
    ('MARKET_EVENT_TRIGGER', 'Piyasa olayı tetikleme, simülatörü durdurma ve başlatma'),
    ('ANNOUNCEMENT_CREATE',  'Duyuru yayınlama'),
    ('ANNOUNCEMENT_UPDATE',  'Duyuru düzenleme'),
    ('ANNOUNCEMENT_DELETE',  'Duyuru silme'),
    ('REPORT_READ',          'Raporları görüntüleme'),
    ('ORDER_CREATE',         'Emir verme'),
    ('ORDER_CANCEL',         'Kendi bekleyen emrini iptal etme'),
    ('PORTFOLIO_READ',       'Kendi portföyünü, emirlerini ve işlem geçmişini görme'),
    ('LEAGUE_CREATE',        'Lig kurma ve kendi ligini yönetme'),
    ('LEAGUE_JOIN',          'Davet koduyla lige katılma ve ligden ayrılma'),
    ('LEAGUE_READ',          'Ligleri ve sıralamayı görme'),
    ('WATCHLIST_MANAGE',     'İzleme listesi yönetme'),
    ('ALERT_MANAGE',         'Fiyat alarmı yönetme');

-- Varsayılan rol-yetki eşlemesi: ADMIN 15, MARKET_MANAGER 10, INVESTOR 8, VIEWER 1 kod
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM (VALUES
    ('ADMIN', 'USER_READ'),
    ('ADMIN', 'USER_CREATE'),
    ('ADMIN', 'USER_UPDATE'),
    ('ADMIN', 'USER_DELETE'),
    ('ADMIN', 'ROLE_MANAGE'),
    ('ADMIN', 'MARKET_MANAGE'),
    ('ADMIN', 'INSTRUMENT_CREATE'),
    ('ADMIN', 'INSTRUMENT_UPDATE'),
    ('ADMIN', 'INSTRUMENT_DELETE'),
    ('ADMIN', 'MARKET_EVENT_TRIGGER'),
    ('ADMIN', 'ANNOUNCEMENT_CREATE'),
    ('ADMIN', 'ANNOUNCEMENT_UPDATE'),
    ('ADMIN', 'ANNOUNCEMENT_DELETE'),
    ('ADMIN', 'REPORT_READ'),
    ('ADMIN', 'LEAGUE_READ'),

    ('MARKET_MANAGER', 'MARKET_MANAGE'),
    ('MARKET_MANAGER', 'INSTRUMENT_CREATE'),
    ('MARKET_MANAGER', 'INSTRUMENT_UPDATE'),
    ('MARKET_MANAGER', 'INSTRUMENT_DELETE'),
    ('MARKET_MANAGER', 'MARKET_EVENT_TRIGGER'),
    ('MARKET_MANAGER', 'ANNOUNCEMENT_CREATE'),
    ('MARKET_MANAGER', 'ANNOUNCEMENT_UPDATE'),
    ('MARKET_MANAGER', 'ANNOUNCEMENT_DELETE'),
    ('MARKET_MANAGER', 'REPORT_READ'),
    ('MARKET_MANAGER', 'LEAGUE_READ'),

    ('INVESTOR', 'ORDER_CREATE'),
    ('INVESTOR', 'ORDER_CANCEL'),
    ('INVESTOR', 'PORTFOLIO_READ'),
    ('INVESTOR', 'LEAGUE_CREATE'),
    ('INVESTOR', 'LEAGUE_JOIN'),
    ('INVESTOR', 'LEAGUE_READ'),
    ('INVESTOR', 'WATCHLIST_MANAGE'),
    ('INVESTOR', 'ALERT_MANAGE'),

    ('VIEWER', 'LEAGUE_READ')
) AS m (role_name, permission_code)
JOIN roles r ON r.name = m.role_name
JOIN permissions p ON p.code = m.permission_code;

-- Piyasalar. Gün boyu açık piyasada açılış = kapanış = 00:00 (FR-SIM-01).
-- NASDAQ'ın gerçek kapanışı İstanbul'da 24:00; gece yarısını geçen aralık olmadığı için 23:59.
INSERT INTO markets (code, name, currency, open_time, close_time, commission_rate, weekend_open) VALUES
    ('BIST',   'Borsa İstanbul', 'TRY', '10:00', '18:00', 0.0020, false),
    ('NASDAQ', 'NASDAQ',         'USD', '17:30', '23:59', 0.0010, false),
    ('CRYPTO', 'Kripto',         'USD', '00:00', '00:00', 0.0010, true),
    ('FX',     'Döviz',          'TRY', '00:00', '00:00', 0.0005, false);

-- Sektörler
INSERT INTO sectors (name) VALUES
    ('Bankacılık'),
    ('Havacılık'),
    ('Teknoloji'),
    ('Enerji'),
    ('Perakende'),
    ('Kripto para'),
    ('Döviz');

-- Örnek varlıklar. Başlangıç fiyatları sanal ve tek para birimindedir (S10), sonrasını simülatör belirler.
INSERT INTO instruments (market_id, sector_id, symbol, name, current_price)
SELECT mk.id, s.id, v.symbol, v.name, v.price
FROM (VALUES
    ('BIST',   'Havacılık',   'THYAO',  'Türk Hava Yolları', 310.0000),
    ('BIST',   'Bankacılık',  'GARAN',  'Garanti BBVA',      130.0000),
    ('BIST',   'Bankacılık',  'AKBNK',  'Akbank',             65.0000),
    ('BIST',   'Teknoloji',   'ASELS',  'Aselsan',           150.0000),
    ('BIST',   'Enerji',      'TUPRS',  'Tüpraş',            170.0000),
    ('BIST',   'Perakende',   'BIMAS',  'BİM',               520.0000),
    ('NASDAQ', 'Teknoloji',   'AAPL',   'Apple',             250.0000),
    ('NASDAQ', 'Teknoloji',   'MSFT',   'Microsoft',         480.0000),
    ('NASDAQ', 'Teknoloji',   'NVDA',   'NVIDIA',            180.0000),
    ('NASDAQ', 'Perakende',   'AMZN',   'Amazon',            230.0000),
    ('CRYPTO', 'Kripto para', 'BTC',    'Bitcoin',         95000.0000),
    ('CRYPTO', 'Kripto para', 'ETH',    'Ethereum',         3500.0000),
    ('FX',     'Döviz',       'USDTRY', 'Dolar/TL',           43.0000),
    ('FX',     'Döviz',       'EURTRY', 'Euro/TL',            50.0000)
) AS v (market_code, sector_name, symbol, name, price)
JOIN markets mk ON mk.code = v.market_code
JOIN sectors s ON s.name = v.sector_name;

-- Her varlığın başlangıç fiyatı fiyat geçmişine ilk kayıt olarak yazılır (FR-MKT-10).
-- now() kullanılmaz (zaman Clock'tan gelir); seed bir kez çalıştığı için sabit an.
INSERT INTO price_history (instrument_id, price, recorded_at)
SELECT id, current_price, TIMESTAMP '2026-12-21 00:00:00'
FROM instruments;
