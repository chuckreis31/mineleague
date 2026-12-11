package com.kuzencraft.sampiyonlar.champion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * LoL "katılım" (takedown = öldürme ya da asist): bir birim öldüğünde, son {@link #PENCERE} içinde ona hasar veren
 * bütün şampiyon oyunculara {@link Champion#katilim} bildirilir (kaç tick önce vurduklarıyla). Roketçi'nin Heyecan'ı,
 * Kılıç Ustası'nın bekleme iadesi gibi pasifler için. Maçta oyuncular ölmez (izleyici olur); {@code Mac} onları da bildirir.
 */
public final class Katilim {
	/** LoL şampiyon asist penceresi: 10 sn. */
	public static final int PENCERE = 200;

	/** hedef → (oyuncu → son hasar tiki) */
	private static final Map<UUID, Map<UUID, Long>> SON_HASAR = new HashMap<>();

	private Katilim() {}

	/** Hasar kaydı (her AFTER_DAMAGE ve öldüren vuruş). */
	public static void hasar(LivingEntity hedef, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || p == hedef || AbilityManager.durum(p) == null) return;
		SON_HASAR.computeIfAbsent(hedef.getUUID(), k -> new HashMap<>()).put(p.getUUID(), hedef.level().getGameTime());
	}

	/** Ölümü bildirir: penceredeki her şampiyon oyuncunun {@link Champion#katilim} kancası çağrılır. */
	public static void oldu(LivingEntity olen, DamageSource kaynak) {
		hasar(olen, kaynak);
		Map<UUID, Long> kayit = SON_HASAR.remove(olen.getUUID());
		if (kayit == null || !(olen.level() instanceof ServerLevel level)) return;
		long simdi = level.getGameTime();
		for (Map.Entry<UUID, Long> en : kayit.entrySet()) {
			long once = simdi - en.getValue();
			if (once > PENCERE) continue;
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(en.getKey());
			PlayerState s = p == null ? null : AbilityManager.durum(p);
			if (s == null || !p.isAlive()) continue;
			// Ölüm olayının içinde (maçta ALLOW_DEATH): bir oyuncunun pasifindeki hata ötekilerin katılımını kesmesin
			Baglam.calistir(p, s.sampiyon.id() + ".katilim", () -> s.sampiyon.katilim(p, s, olen, (int) once));
			// Ödünç kit sürerken asıl şampiyonun katılım pasifi de işler (Viego ele geçirmedeyken de yeni hortlak çıkar)
			KitOdunc.asilaDa(p, a -> Baglam.calistir(p, a.sampiyon.id() + ".katilim", () -> a.sampiyon.katilim(p, a, olen, (int) once)));
			HataKalkani.calistir("rün katılımı (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.stat.Runler.katilim(p, olen, kaynak.getEntity() == p)); // Zafer, Efsane, Hasat...
			HataKalkani.calistir("eşya katılımı (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleriTank.katilim(p, olen, kaynak.getEntity() == p)); // Şan (Kara Mühür, Ruh Hırsızı)
			HataKalkani.calistir("eşya katılımı (fiziksel) (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleriFiziksel.katilim(p, olen, (int) once)); // Meydan Okuma, Ziyafet, Gizemli Nişan
			HataKalkani.calistir("eşya katılımı (büyücü) (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.katilim(p, olen, (int) once)); // Ölümden Hayat
			HataKalkani.calistir("eşya katılımı (dövüşçü) (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleriDovuscu.katilim(p, olen, (int) once, kaynak.getEntity() == p)); // Katliam, Issızlık
			HataKalkani.calistir("eşya katılımı (nişancı) (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleriNisanci.katilim(p, olen, (int) once, kaynak.getEntity() == p)); // Akış, Yücelik, Sabotaj, Vergi
			if (sampiyonMu(olen)) HataKalkani.calistir("rol görevi katılımı (" + p.getScoreboardName() + ")",
					() -> com.kuzencraft.sampiyonlar.mac.RolGorevi.katilim(p));
		}
		// Eski kayıtları ara sıra temizle
		if (SON_HASAR.size() > 512) SON_HASAR.values().removeIf(m -> m.values().stream().allMatch(t -> simdi - t > PENCERE));
	}

	/**
	 * Şampiyon sayılır mı? Oyuncular ve (maç dışı denemelerde şampiyonun yerini tutan) vanilla yaratıklar; minyonlar,
	 * orman canavarları ve yapılar değil.
	 */
	public static boolean sampiyonMu(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla || !(e instanceof LolBirimi) && !(e instanceof Yapi);
	}

	/** Maç başı/sonu temizliği ({@link MacTemizligi}): maç öncesi verilen hasar maçta asist saydırmasın. */
	public static void hepsiniTemizle() {
		SON_HASAR.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("Katilim", Katilim::hepsiniTemizle); } // sıfırlama defteri
}
