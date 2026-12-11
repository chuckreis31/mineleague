package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Baglam;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.Pasif;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Tank / destek / büyücü eşyalarının pasif ve etkinleri ({@link EsyaPasifleri}'nin eki; o sınıf buraya tek satırlık çağrılarla
 * bağlanır). Tipler (json {@code "tip"}):
 * <ul>
 *   <li>{@code san}: Kara Mühür / Ruh Hırsızı "Şan" yükü (öldürme/asist kazanır, ölünce gider; {@link KaliciYuk}'te durur,
 *       yükseltince taşınır).</li>
 *   <li>{@code hiclikDirenci}: Hiçlik Kabuğu (şampiyon savaşında 5 sn sonra bonus zırh/BD +%30).</li>
 *   <li>{@code senlik}: Şenlik Borusu (rakip şampiyonu yavaşlatınca/hareketsizleştirince hız + dostlara saldırı hızı aurası).</li>
 *   <li>{@code fedakarlik} + etkin {@code and}: Şövalye Andı (Layık dosta bağlanma, hasar yönlendirme, iyileşme).</li>
 *   <li>{@code kiragiFirtinasi}: Kırağı Sancağı (ulti atışında fırtına).</li>
 *   <li>{@code ivme}: Batık Gemi Zırhı (harekette yük, sonraki vuruşta ek hasar).</li>
 *   <li>{@code canliKosum}: Canlı Koşum (Hayat Çizgisi grubu: düşük canda bonus can + yenilenme).</li>
 *   <li>{@code firtinaAkini}: Fırtına Akını (2,5 sn'de %25 can hasarı → Sağanak).</li>
 *   <li>{@code buyuKilici} eki: Alacakaranlık'ın iyileşmesi ve isabet etkilerini tekrarı ({@link #buyuKiliciEk}).</li>
 * </ul>
 * Bütün sayılar {@code lol_degerleri.json → ekonomi.esyalar}.
 */
public final class EsyaPasifleriTank {
	/** Şan yükünün {@link KaliciYuk} anahtarı. */
	public static final String SAN = "esya.san";

	/** Oyuncu başına durum (testler okuyabilsin diye açık). */
	public static final class Durum {
		/** Şenlik bitişi (tick; yoksa -1). */
		public long senlikBitis = -1;
		/** Batık Gemi Zırhı ivme yükü (0-100) ve son konum. */
		public double ivme;
		Vec3 sonKonum;
		/** Canlı Koşum: yenilenme bitişi ve tick başına iyileşme. */
		public long kosumBitis = -1;
		double kosumTik;
		/** Kırağı Sancağı: hazırlanma bitişi (fırtına bekliyor), fırtına bitişi, sonraki kullanılabilir tick. */
		public long zekeHazir = -1, zekeBitis = -1, zekeBekleme;
		/** Fırtına Akını: sonraki Sağanak'ın kullanılabileceği tick. */
		public long saganakHazir;
		/** Fırtına Akını: hedef kimliği → (tick, kayıp oranı) kayıtları. */
		final Map<Integer, List<double[]>> akin = new HashMap<>();
		/** Hiçlik Kabuğu'nun şu an verdiği bonuslar. */
		public double hiclikZirh, hiclikBd;
	}

	private record Saganak(UUID kaynak, LivingEntity hedef, ServerLevel level, long zaman, JsonObject v) {}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	/** Şövalye Andı: and sahibi → Layık dost. */
	private static final Map<UUID, LivingEntity> ANDLAR = new HashMap<>();
	private static final List<Saganak> SAGANAKLAR = new ArrayList<>();

	private EsyaPasifleriTank() {}

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
		ANDLAR.clear();
		SAGANAKLAR.clear();
	}

	/** Şampiyon değişti / bırakıldı: ondan kaynaklanan bekleyen Sağanak patlamalarını siler. */
	static void oyuncuTemizle(UUID oyuncu) {
		SAGANAKLAR.removeIf(s -> s.kaynak.equals(oyuncu));
	}

	private static boolean sampiyon(LivingEntity e) {
		return e instanceof ServerPlayer && Hasar.statlar(e) != null || e instanceof Kukla;
	}

	private static boolean canavar(LivingEntity e) {
		return e instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || e instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar;
	}

	private static int tick(JsonObject v, String k) {
		return (int) Math.round(v.get(k).getAsDouble() * 20);
	}

	// --- Kurulum (EsyaPasifleri.guncelle / statlariTemizle) ------------------------------------------------------

	/** Eşyalar değişti: artık olmayan pasiflerin bonusları ve bağları kalkar, Şan yükü yeni sınıra kırpılır. */
	public static void guncelle(ServerPlayer p, Statlar st) {
		if (EsyaPasifleri.pasif(p, "fedakarlik") == null) ANDLAR.remove(p.getUUID());
		Durum d = DURUMLAR.get(p.getUUID());
		if (d != null && EsyaPasifleri.pasif(p, "hiclikDirenci") == null && st != null) hiclikUygula(st, d, 0, 0);
		if (d != null && EsyaPasifleri.pasif(p, "ivme") == null) d.ivme = 0;
		Pasif san = EsyaPasifleri.pasif(p, "san");
		// LoL: Şan eşyada durur; satılınca gider, Kara Mühür → Ruh Hırsızı yükseltmesinde kalır
		if (san == null) KaliciYuk.ayarla(p, SAN, 0);
		else KaliciYuk.ayarla(p, SAN, Math.min(san.d("enFazla"), KaliciYuk.al(p, SAN)));
		if (st != null) sanUygula(p, st);
	}

	/** Maç başı/sonu: pasiflerden gelen kalıcı bonuslar kalkar. */
	public static void statlariTemizle(Statlar st) {
		st.kaliciAyarla("ap", "san", 0);
		st.kaliciAyarla("hareket", "san", 0);
		st.kaliciAyarla("zirh", "hiclik", 0);
		st.kaliciAyarla("buyuDirenci", "hiclik", 0);
		for (String k : new String[] {"senlik", "senlikHiz", "ivme", "canliKosum", "canliKosumSebat"}) st.geciciKaldir(k);
	}

	// --- Şan (Kara Mühür, Ruh Hırsızı) -----------------------------------------------------------------------------

	/** Şampiyon katılımı ({@code Katilim}): öldürme ya da asist Şan yükü verir. */
	public static void katilim(ServerPlayer p, LivingEntity olen, boolean olduren) {
		Pasif x = EsyaPasifleri.pasif(p, "san");
		if (x == null || olen == p || !sampiyon(olen) || p.isAlliedTo(olen)) return;
		double once = KaliciYuk.al(p, SAN);
		double yeni = Math.min(x.d("enFazla"), once + (olduren ? x.d("oldurme") : x.d("asist")));
		KaliciYuk.ayarla(p, SAN, yeni);
		Statlar st = Hasar.statlar(p);
		if (st != null) sanUygula(p, st);
		if (yeni > once) p.level().sendParticles(ParticleTypes.SOUL, p.getX(), p.getY(1.0), p.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
	}

	/** Oyuncu öldü: Şan yükünün bir kısmı gider. */
	public static void oldu(ServerPlayer p) {
		Pasif x = EsyaPasifleri.pasif(p, "san");
		if (x == null) return;
		KaliciYuk.ayarla(p, SAN, Math.max(0, KaliciYuk.al(p, SAN) - x.d("olumKaybi")));
		Statlar st = Hasar.statlar(p);
		if (st != null) sanUygula(p, st);
	}

	/** Şu anki Şan yükü. */
	public static int san(ServerPlayer p) {
		return (int) Math.round(KaliciYuk.al(p, SAN));
	}

	private static void sanUygula(ServerPlayer p, Statlar st) {
		Pasif x = EsyaPasifleri.pasif(p, "san");
		double yuk = x == null ? 0 : KaliciYuk.al(p, SAN);
		st.kaliciAyarla("ap", "san", yuk * (x == null ? 0 : x.d("apYuk")));
		st.kaliciAyarla("hareket", "san", x != null && x.d("hizEsigi") > 0 && yuk >= x.d("hizEsigi") ? x.d("hareket") : 0);
	}

	// --- Hasar hattı (Hasar.ver / birimden) ---------------------------------------------------------------------------

	/**
	 * Şövalye Andı (Fedakârlık): Layık dosta gelen fiziksel/büyü hasarının bir kısmı (direnç öncesi) and sahibine gider.
	 * @return dosta kalan miktar
	 */
	public static double yonlendir(Entity kaynak, LivingEntity hedef, double miktar, Hasar.Tur tur) {
		if (ANDLAR.isEmpty() || tur == Hasar.Tur.GERCEK || miktar <= 0) return miktar;
		ServerPlayer sahip = andSahibi(hedef, true);
		if (sahip == null || sahip == kaynak) return miktar;
		Pasif x = EsyaPasifleri.pasif(sahip, "fedakarlik");
		if (sahip.getHealth() <= sahip.getMaxHealth() * x.d("canEsigi")) return miktar;
		double pay = miktar * x.d("yonlendirme");
		if (kaynak instanceof ServerPlayer kp) Hasar.proc(() -> Hasar.ver(kp, sahip, pay, tur, false));
		else if (kaynak instanceof net.minecraft.world.entity.Mob m) Hasar.birimden(m, sahip, pay, tur);
		else return miktar; // kaynağı belli olmayan hasar yönlendirilmez
		return miktar - pay;
	}

	/** Layık dostun ({@code dost}) bağlı ve menzildeki and sahibi; yoksa null. */
	private static ServerPlayer andSahibi(LivingEntity dost, boolean canli) {
		for (Map.Entry<UUID, LivingEntity> en : ANDLAR.entrySet()) {
			if (en.getValue() != dost || dost.level().getServer() == null) continue;
			ServerPlayer s = dost.level().getServer().getPlayerList().getPlayer(en.getKey());
			if (s == null || !s.isAlive() || s.isSpectator() || s.level() != dost.level()) return null;
			Pasif x = EsyaPasifleri.pasif(s, "fedakarlik");
			if (x == null) return null;
			if (canli && !dost.isAlive()) return null;
			// Bağ menzili merkezden kenara (LoL "center to edge")
			if (s.distanceTo(dost) > LolVeri.blok(x.d("bagMenzili")) + dost.getBbWidth() / 2) return null;
			return s;
		}
		return null;
	}

	/** Bir şampiyon hasar verdi ({@link EsyaPasifleri#hasarVerildi}): Fedakârlık iyileşmesi, Fırtına Akını. */
	public static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, float kayip, Hasar.Tur tur, boolean otomatik, boolean proc) {
		if (kayip <= 0 || hedef == kaynak || !sampiyon(hedef)) return;
		// Öldüren vuruşta hedef artık canlı değil (dusmanMi canlı ister): takımla bak
		if (hedef.isAlive() ? !KitleKontrol.dusmanMi(kaynak, hedef) : kaynak.isAlliedTo(hedef)) return;
		// Fedakârlık: Layık dostun şampiyonlara verdiği hasarın %12'si kadar and sahibi iyileşir
		if (!ANDLAR.isEmpty()) {
			ServerPlayer sahip = andSahibi(kaynak, true);
			if (sahip != null) {
				double lol = Hasar.lolOlcekli(hedef) ? kayip : kayip * Hasar.VANILLA_OLCEK;
				Destek.iyilestir(sahip, (float) (lol * EsyaPasifleri.pasif(sahip, "fedakarlik").d("iyilesmeOrani")), false);
			}
		}
		Pasif x = EsyaPasifleri.pasif(kaynak, "firtinaAkini");
		if (x != null) firtinaAkini(kaynak, hedef, kayip, x);
	}

	// --- Hayat Çizgisi grubu: Canlı Koşum -------------------------------------------------------------------------------

	/**
	 * Canlı Koşum: can %30'un altına inecekse önce bonus can + yenilenme. Hayat Çizgisi beklemesini (Kalkanlı Yay, Pençe
	 * Eldiveni) paylaşır. @return bu oyuncuda Canlı Koşum var mı (varsa öteki Hayat Çizgisi denenmez)
	 */
	public static boolean canliKosum(LivingEntity hedef, double son) {
		Pasif x = EsyaPasifleri.pasif(hedef, "canliKosum");
		if (x == null || !(hedef instanceof ServerPlayer p)) return false;
		EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < ed.hayatHazir) return true;
		if (p.getHealth() + p.getAbsorptionAmount() - son >= p.getMaxHealth() * x.d("esik")) return true;
		Statlar st = Hasar.statlar(p);
		if (st == null) return true;
		ed.hayatHazir = simdi + x.tick("bekleme");
		int sure = x.tick("sure");
		Destek.azamiCanEkle(p, LolVeri.seviyeArasi(x.d("canSv1"), x.d("canSv18"), st.seviye), sure, "canli_kosum");
		double toplam = LolVeri.seviyeArasi(x.d("iyilesmeSv1"), x.d("iyilesmeSv18"), st.seviye)
				+ x.d("bonusZirhOrani") * st.bonusZirh() + x.d("bonusBuyuDirenciOrani") * st.bonus("buyuDirenci");
		Durum d = durum(p);
		d.kosumBitis = simdi + sure;
		d.kosumTik = toplam / Math.max(1, sure);
		st.geciciEkle("hareket", "canliKosum", x.d("hareket"), sure, simdi);
		st.geciciEkle("sebat", "canliKosumSebat", x.d("sebat"), sure, simdi);
		GeciciOznitelik.ekle(p, Attributes.SCALE, com.kuzencraft.sampiyonlar.Sampiyonlar.id("canli_kosum"), x.d("boyut"),
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, sure);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.8F);
		p.level().sendParticles(ParticleTypes.ITEM_SLIME, p.getX(), p.getY(1.0), p.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
		return true;
	}

	// --- Normal vuruş ---------------------------------------------------------------------------------------------------

	/** İsabet etkileri döngüsünün eki ({@link EsyaPasifleri#isabetEtkileri}): Gemi Batıran. */
	public static void isabet(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x, boolean vurus) {
		if (!"ivme".equals(x.tip()) || !vurus) return;
		Durum d = durum(p);
		if (d.ivme <= 0) return;
		double yuk = Math.min(x.d("enFazlaYuk"), d.ivme);
		d.ivme = 0;
		st.geciciKaldir("ivme");
		double h = yuk * x.d("yukHasari") + yuk / x.d("enFazlaYuk") * x.d("temelAdOrani") * st.temelAd();
		Hasar.procHasar(p, hedef, h, Hasar.Tur.FIZIKSEL);
		if (yuk >= x.d("enFazlaYuk")) {
			p.level().sendParticles(ParticleTypes.SPLASH, hedef.getX(), hedef.getY(0.5), hedef.getZ(), 25, 0.4, 0.4, 0.4, 0.2);
			p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 0.7F);
		}
	}

	/**
	 * Büyü Kılıcı'nın eki (Alacakaranlık): güçlü vuruş seni iyileştirir ve {@code isabetTekrar} sn sonra isabet etkilerini
	 * bir kez daha uygular (Büyü Kılıcı'nı harcamadan).
	 */
	public static void buyuKiliciEk(ServerPlayer p, Statlar st, LivingEntity hedef, Pasif x) {
		double iy = x.d("iyilesmeApOrani") * st.ap() + x.d("iyilesmeBonusCanOrani") * st.bonusCan();
		if (iy > 0) Destek.iyilestir(p, (float) iy, false);
		if (x.d("isabetTekrar") > 0) {
			Zamanlayici.sonra(p, Math.max(1, x.tick("isabetTekrar")), () -> {
				if (hedef.isAlive()) EsyaPasifleri.isabetEtkileri(p, hedef, false, false);
			});
		}
	}

	// --- Yetenek / kitle kontrol kancaları ---------------------------------------------------------------------------

	/** Yetenek kullanıldı: Kırağı Sancağı (ulti). */
	public static void yetenekKullanildi(ServerPlayer p, int slot) {
		if (slot != 3) return;
		Pasif x = EsyaPasifleri.pasif(p, "kiragiFirtinasi");
		if (x == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.zekeBekleme) return;
		d.zekeBekleme = simdi + x.tick("bekleme");
		d.zekeHazir = simdi + x.tick("hazirSure");
	}

	/**
	 * Bir kitle kontrol uygulandı ({@code KitleKontrol}): Şenlik Borusu. Sahibi {@code kaynak} ya da o an çalışan yetenek
	 * bağlamı ({@link Baglam}).
	 */
	public static void kitleKontrol(LivingEntity e, Entity kaynak, int tick) {
		if (tick <= 0) return;
		ServerPlayer sahip = kaynak instanceof ServerPlayer sp ? sp : Runler.baglamdaki();
		if (sahip == null || e == sahip) return;
		Pasif x = EsyaPasifleri.pasif(sahip, "senlik");
		if (x == null || !sampiyon(e) || !KitleKontrol.dusmanMi(sahip, e)) return;
		Statlar st = Hasar.statlar(sahip);
		if (st == null) return;
		long simdi = sahip.level().getGameTime();
		int sure = (int) Math.round(x.tick("sure") * (st.yakin() ? 1 : x.d("uzakSureCarpani")));
		durum(sahip).senlikBitis = simdi + sure;
		st.geciciEkle("hareketDuz", "senlikHiz", x.d("hareketDuz"), sure, simdi);
		sahip.level().playSound(null, sahip.getX(), sahip.getY(), sahip.getZ(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	// --- Etkin: Şövalye Andı -------------------------------------------------------------------------------------------

	/** And (eşya tuşu): nişangahtaki dost şampiyonu Layık seçer. @return hata ({@code Ceviri.kod}) ya da null */
	public static String and(ServerPlayer p, JsonObject a) {
		LivingEntity dost = Hedefleme.nisanAlinanDost(p, LolVeri.blok(a.get("menzil").getAsDouble()));
		if (dost == null || !sampiyon(dost)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.and_hedef_yok");
		return andBagla(p, dost);
	}

	/** Bağı kurar (testler de çağırır). @return hata ya da null */
	public static String andBagla(ServerPlayer p, LivingEntity dost) {
		// LoL: bağ kurmuş and sahibi başkasının Layık'ı olamaz
		if (dost instanceof ServerPlayer dp && ANDLAR.containsKey(dp.getUUID())) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.esya_mesaj.and_bagli");
		}
		// Bir dost tek andla Layık olur: yeni and eskisini koparır; bağ kuran da artık kimsenin Layık'ı değildir (zincir olmasın)
		ANDLAR.values().removeIf(v -> v == dost || v == p);
		ANDLAR.put(p.getUUID(), dost);
		p.sendOverlayMessage(Component.translatable("sampiyonlar.esya_mesaj.and_baglandi", dost.getDisplayName()).withStyle(ChatFormatting.GOLD));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		return null;
	}

	/** Oyuncunun Layık dostu (yoksa null; testler). */
	public static LivingEntity layik(ServerPlayer p) {
		return ANDLAR.get(p.getUUID());
	}

	// --- Fırtına Akını ---------------------------------------------------------------------------------------------------

	private static void firtinaAkini(ServerPlayer p, LivingEntity hedef, float kayip, Pasif x) {
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.saganakHazir) return;
		List<double[]> l = d.akin.computeIfAbsent(hedef.getId(), k -> new ArrayList<>());
		l.add(new double[] {simdi, kayip / Math.max(1e-6, hedef.getMaxHealth())});
		l.removeIf(k -> simdi - k[0] > x.tick("pencere"));
		double toplam = 0;
		for (double[] k : l) toplam += k[1];
		if (toplam < x.d("esikOrani")) return;
		d.akin.clear();
		d.saganakHazir = simdi + x.tick("bekleme");
		SAGANAKLAR.add(new Saganak(p.getUUID(), hedef, p.level(), simdi + x.tick("gecikme"), x.v()));
		p.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, hedef.getX(), hedef.getY(1.0), hedef.getZ(), 15, 0.3, 0.5, 0.3, 0.1);
	}

	/** Bekleyen Sağanak sayısı (testler). */
	public static int saganakSayisi() {
		return SAGANAKLAR.size();
	}

	// --- Tick ---------------------------------------------------------------------------------------------------------

	/** {@link EsyaPasifleri#tick}: oyuncu döngüsünden sonra. */
	public static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (EsyaPasifleri.pasifler(p).isEmpty() && !DURUMLAR.containsKey(p.getUUID())) continue;
			com.kuzencraft.sampiyonlar.champion.HataKalkani.calistir("tank eşyaları (" + p.getScoreboardName() + ")", () -> oyuncuTick(p));
		}
		if (!SAGANAKLAR.isEmpty() && !com.kuzencraft.sampiyonlar.champion.HataKalkani.calistir("eşya: sağanak", () -> saganakTick(server))) {
			SAGANAKLAR.clear();
		}
		if (!ANDLAR.isEmpty() && server.getTickCount() % 10 == 0) andGorseli(server);
	}

	private static void oyuncuTick(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		if (st == null || !p.isAlive() || p.isSpectator()) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.kosumBitis) Destek.iyilestir(p, (float) d.kosumTik, false);
		for (Pasif x : EsyaPasifleri.pasifler(p)) {
			switch (x.tip()) {
				case "hiclikDirenci" -> hiclik(p, st, d, x, simdi);
				case "senlik" -> senlikAura(p, st, d, x, simdi);
				case "ivme" -> ivme(p, st, d, x, simdi);
				case "kiragiFirtinasi" -> kiragi(p, d, x, simdi);
				default -> {}
			}
		}
	}

	private static void hiclik(ServerPlayer p, Statlar st, Durum d, Pasif x, long simdi) {
		EsyaPasifleri.Durum ed = EsyaPasifleri.durum(p);
		boolean dolu = EsyaPasifleri.savasta(ed, simdi) && (simdi - ed.savasBaslangic) / 20.0 >= x.d("enFazlaYuk") * x.d("yukSure");
		if (!dolu) {
			if (d.hiclikZirh != 0 || d.hiclikBd != 0) hiclikUygula(st, d, 0, 0);
			return;
		}
		// Kendi bonusu hariç bonus direnç (kendini büyütmesin)
		double zirh = st.bonusZirh() - d.hiclikZirh, bd = st.bonus("buyuDirenci") - d.hiclikBd;
		hiclikUygula(st, d, Math.max(0, zirh) * x.d("oran"), Math.max(0, bd) * x.d("oran"));
		if (simdi % 10 == 0) p.level().sendParticles(new DustParticleOptions(0x6A2C9A, 1.0F), p.getX(), p.getY(1.0), p.getZ(), 4, 0.4, 0.6, 0.4, 0);
	}

	private static void hiclikUygula(Statlar st, Durum d, double zirh, double bd) {
		d.hiclikZirh = zirh;
		d.hiclikBd = bd;
		st.kaliciAyarla("zirh", "hiclik", zirh);
		st.kaliciAyarla("buyuDirenci", "hiclik", bd);
	}

	private static void senlikAura(ServerPlayer p, Statlar st, Durum d, Pasif x, long simdi) {
		if (simdi >= d.senlikBitis || simdi % 10 != 0) return;
		double hiz = st.yakin() ? x.d("saldiriHiziYakin") : x.d("saldiriHiziUzak");
		int sure = x.tick("auraSure") + 10; // sonraki tazelemeye dek sürsün
		for (LivingEntity e : KitleKontrol.alandakiDostlar(p, p.position(), LolVeri.blok(x.d("yaricap")), 4)) {
			Statlar es = Hasar.statlar(e);
			if (es != null && e instanceof ServerPlayer) es.geciciEkle("saldiriHizi", "senlik", hiz, sure, simdi);
		}
		p.level().sendParticles(ParticleTypes.NOTE, p.getX(), p.getY(2.1), p.getZ(), 1, 0.3, 0.1, 0.3, 1);
	}

	private static void ivme(ServerPlayer p, Statlar st, Durum d, Pasif x, long simdi) {
		Vec3 simdiki = p.position();
		boolean hareket = d.sonKonum != null && simdiki.subtract(d.sonKonum).horizontalDistance() > x.d("mcHareketEsigi");
		d.sonKonum = simdiki;
		if (hareket && d.ivme < x.d("enFazlaYuk")) d.ivme = Math.min(x.d("enFazlaYuk"), d.ivme + x.d("enFazlaYuk") / Math.max(1, x.tick("dolmaSure")));
		if (d.ivme > 0) st.geciciEkle("hareketDuz", "ivme", d.ivme / x.d("enFazlaYuk") * x.d("hareketDuz"), 2, simdi);
		if (d.ivme >= x.d("enFazlaYuk") && simdi % 4 == 0) {
			p.level().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
		}
	}

	private static void kiragi(ServerPlayer p, Durum d, Pasif x, long simdi) {
		ServerLevel level = p.level();
		double r = LolVeri.blok(x.d("yaricap"));
		if (d.zekeHazir >= 0) {
			boolean yakinda = false;
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3)) if (sampiyon(e)) yakinda = true;
			if (yakinda || simdi >= d.zekeHazir) {
				d.zekeHazir = -1;
				d.zekeBitis = simdi + x.tick("sure");
				level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 0.6F);
			}
		}
		if (simdi >= d.zekeBitis) return;
		int aralik = Math.max(1, x.tick("aralik"));
		if (simdi % 2 == 0) {
			for (int i = 0; i < 8; i++) {
				double a = (simdi * 0.15) + i * Math.PI / 4;
				level.sendParticles(i % 2 == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.FLAME, p.getX() + Math.cos(a) * r, p.getY() + 0.6,
						p.getZ() + Math.sin(a) * r, 1, 0, 0.1, 0, 0);
			}
		}
		if ((d.zekeBitis - simdi) % aralik != 0) return;
		double tikHasar = x.d("saniyeHasar") * x.d("aralik");
		List<LivingEntity> hedefler = new ArrayList<>();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3)) if (sampiyon(e) || canavar(e)) hedefler.add(e);
		Baglam.icinde(p, () -> Hasar.proc(() -> {
			for (LivingEntity e : hedefler) {
				KitleKontrol.yavaslat(e, aralik + 2, x.d("yavaslatma"));
				Hasar.procHasar(p, e, tikHasar, Hasar.Tur.BUYU);
			}
		}));
	}

	private static void saganakTick(MinecraftServer server) {
		List<Runnable> isler = new ArrayList<>();
		for (Iterator<Saganak> it = SAGANAKLAR.iterator(); it.hasNext();) {
			Saganak s = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(s.kaynak);
			long simdi = s.level.getGameTime();
			if (p == null) {
				it.remove();
				continue;
			}
			Statlar st = Hasar.statlar(p);
			double hasar = s.v.get("sabit").getAsDouble() + s.v.get("apOrani").getAsDouble() * (st == null ? 0 : st.ap());
			if (!s.hedef.isAlive()) {
				// Hedef çarpmadan öldü: olduğu yerde elektrik alanı, çevredeki rakip şampiyonlara aynı hasar
				it.remove();
				Vec3 m = s.hedef.position();
				double r = LolVeri.blok(s.v.get("yaricap").getAsDouble());
				isler.add(() -> Hasar.proc(() -> {
					for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, m, r, 4)) if (sampiyon(e)) Hasar.procHasar(p, e, hasar, Hasar.Tur.BUYU);
				}));
				s.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y + 0.5, m.z, 60, r * 0.4, 0.3, r * 0.4, 0.2);
				continue;
			}
			if (simdi < s.zaman) continue;
			it.remove();
			isler.add(() -> Hasar.procHasar(p, s.hedef, hasar, Hasar.Tur.BUYU));
			s.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.hedef.getX(), s.hedef.getY(1.0), s.hedef.getZ(), 40, 0.2, 1.2, 0.2, 0.3);
			s.level.playSound(null, s.hedef.getX(), s.hedef.getY(), s.hedef.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.4F);
		}
		isler.forEach(Runnable::run);
	}

	/** And bağı: sahipten dosta altın toz çizgisi (menzildeyken). */
	private static void andGorseli(MinecraftServer server) {
		for (Map.Entry<UUID, LivingEntity> en : ANDLAR.entrySet()) {
			ServerPlayer s = server.getPlayerList().getPlayer(en.getKey());
			LivingEntity dost = en.getValue();
			if (s == null || !dost.isAlive() || andSahibi(dost, true) != s) continue;
			Vec3 a = s.position().add(0, 1.0, 0), b = dost.position().add(0, 1.0, 0);
			int n = (int) Math.min(24, a.distanceTo(b) * 1.5);
			for (int i = 1; i < n; i++) {
				Vec3 c = a.lerp(b, i / (double) n);
				s.level().sendParticles(new DustParticleOptions(0xFFD060, 0.6F), c.x, c.y, c.z, 1, 0, 0, 0, 0);
			}
		}
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("EsyaPasifleriTank", EsyaPasifleriTank::sifirla); } // sıfırlama defteri
}
