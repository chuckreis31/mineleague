-- MineLeague geri bildirim alıcısı: D1 (SQLite) tabloları.
-- Çalıştırma: npx wrangler d1 execute mineleague-geribildirim --remote --file=schema.sql
-- Birden çok kez çalıştırmak zararsızdır (IF NOT EXISTS).
--
-- GİZLİLİK: Bu tablolarda IP adresi, kullanıcı adı, UUID, User-Agent, ülke vb. alan YOKTUR ve eklenmemelidir.

CREATE TABLE IF NOT EXISTS geribildirim (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  alinma      TEXT    NOT NULL,   -- alınma zamanı, UTC, ISO 8601 (2026-11-18T14:03:21.123Z)
  metin       TEXT    NOT NULL,   -- temizlenmiş serbest metin (en çok 1000 karakter; boş olabilir)
  puan        INTEGER NOT NULL,   -- 0 = puan verilmedi, 1-5
  konu        TEXT    NOT NULL,   -- genel | denge | hata | oneri
  sampiyon    TEXT    NOT NULL,   -- şampiyon kimliği ([a-z0-9_]) ya da boş
  dil         TEXT    NOT NULL,   -- ör. tr_tr
  mod_surumu  TEXT    NOT NULL,   -- ör. 0.51.0
  mac_id      TEXT,               -- maç kimliği (olmayabilir)
  kaynak      TEXT    NOT NULL    -- pencere | komut
);
CREATE INDEX IF NOT EXISTS geribildirim_alinma ON geribildirim (alinma);

-- Hız sınırı sayaçları. "anahtar" ham IP DEĞİL: SHA-256(TUZ | gün | IP) özetidir; tuz her gün değiştiği için
-- aynı IP'nin iki ayrı gündeki özeti eşleşmez. Satırlar bir gün sonra silinir. Genel günlük sayaç için anahtar '*'.
-- Maç sayaçları geri bildirimden ayrıdır: pencere 'MS...' / 'MG...'; sunucu başına sayaçta anahtar 'sunucu:<16 hane>'.
CREATE TABLE IF NOT EXISTS hiz_sayac (
  anahtar  TEXT    NOT NULL,
  pencere  TEXT    NOT NULL,      -- 'S2026-11-18T14' (saat) ya da 'G2026-11-18' (gün)
  gun      TEXT    NOT NULL,      -- 2026-11-18 (temizlik için)
  sayi     INTEGER NOT NULL,
  PRIMARY KEY (anahtar, pencere)
);
CREATE INDEX IF NOT EXISTS hiz_sayac_gun ON hiz_sayac (gun);

-- Maç verisi (docs/arge/12_mac_verisi_toplama.md). goc/002_mac.sql ile AYNI olmalı (test denetler); mevcut kurulum
-- göç dosyasını çalıştırır. Oyuncu adı/kimliği, IP, sunucu adı/adresi yoktur; şampiyon istatistiği "veri"den hesaplanır.
CREATE TABLE IF NOT EXISTS mac (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  alinma        TEXT    NOT NULL,   -- alınma GÜNÜ, UTC (YYYY-MM-DDT00:00:00.000Z; saat saklanmaz, F12; saklama/temizlik buna bakar)
  gun           TEXT    NOT NULL,   -- maç günü (gövdeden), YYYY-MM-DD
  sunucu        TEXT    NOT NULL,   -- rastgele sunucu numarası, 16 onaltılık hane
  mod_surumu    TEXT    NOT NULL,
  mc_surumu     TEXT    NOT NULL,
  sure_sn       INTEGER NOT NULL,   -- 300-14400
  kazanan       TEXT    NOT NULL,   -- mavi | kirmizi
  insan_sayisi  INTEGER NOT NULL,   -- paylaşmayanlar dahil
  bot_sayisi    INTEGER NOT NULL,
  bot_zorluk    TEXT,               -- bot yoksa NULL
  kopya         TEXT    NOT NULL UNIQUE, -- yineleme özeti: SHA-256(sunucu|gun|sureSn|oyuncular)
  veri          TEXT    NOT NULL    -- doğrulanmış gövdenin "veri" nesnesi (yalnız sözleşme alanları), JSON
);
CREATE INDEX IF NOT EXISTS mac_alinma ON mac (alinma);
CREATE INDEX IF NOT EXISTS mac_sunucu ON mac (sunucu);
