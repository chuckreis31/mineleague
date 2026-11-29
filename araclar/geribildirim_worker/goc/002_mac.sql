-- Göç 002: maç verisi tablosu (docs/arge/12_mac_verisi_toplama.md §4, §6).
-- Mevcut kurulumda bir kez: npx wrangler d1 execute mineleague-geribildirim --remote --file=goc/002_mac.sql
-- Yeni kurulumda gerekmez (schema.sql bunu da içerir). Birden çok kez çalıştırmak zararsızdır (IF NOT EXISTS).
--
-- GİZLİLİK: oyuncu adı, oyuncu kimliği, IP, sunucu adı/adresi YOKTUR. "sunucu" sunucunun kendi ürettiği rastgele
-- 16 haneli numaradır. Şampiyon istatistiği ayrı tabloda tutulmaz; "veri" JSON'undan (json_each) hesaplanır.

CREATE TABLE IF NOT EXISTS mac (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  alinma        TEXT    NOT NULL,   -- alınma zamanı, UTC, ISO 8601 (saklama/temizlik buna bakar)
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
