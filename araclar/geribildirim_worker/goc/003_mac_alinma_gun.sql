-- Göç 003: maç satırlarında alınma zamanı güne yuvarlanır (Fable F12; gizlilik metni "maçın günü, saat yok" der).
-- Worker 21 Kasım 2026'dan beri yeni satırları zaten gün başı (T00:00:00.000Z) yazar; bu, eskileri düzeltir.
-- Mevcut kurulumda bir kez: npx wrangler d1 execute mineleague-geribildirim --remote --file=goc/003_mac_alinma_gun.sql
-- Birden çok kez çalıştırmak zararsızdır.
UPDATE mac SET alinma = substr(alinma, 1, 10) || 'T00:00:00.000Z' WHERE alinma <> substr(alinma, 1, 10) || 'T00:00:00.000Z';
