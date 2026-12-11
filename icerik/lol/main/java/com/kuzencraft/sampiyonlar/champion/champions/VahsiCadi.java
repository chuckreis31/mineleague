package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Donusum;
import com.kuzencraft.sampiyonlar.champion.GizliTuzak;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.Cali;
import com.kuzencraft.sampiyonlar.mac.EkGorus;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Vahşi Cadı (Nidalee esinli): insan ↔ puma dönüşen ormancı avcı. Parti 21; iki formu ortak {@link Donusum}, kapanı
 * {@link GizliTuzak}.
 * <ul>
 *   <li>Pasif – Pusu: çalıda hız; mızrak / kapan isabet eden rakibi 4 sn Avlanan yapar (açığa çıkar); Avlanan yakında
 *       görünürken hız; insanken Avlanan işaretlemek dönüşümün beklemesini sıfırlar; pumanın yetenekleri Avlanana güçlenir.</li>
 *   <li>İnsan (uzak, 525): 1 Av Mızrağı (uzaklıkla güçlenen mızrak), 2 Diken Kapanı (gizli kapan), 3 Yaban Pınarı (iyileştirme +
 *       saldırı hızı).</li>
 *   <li>Puma (yakın, 125): 1 Pençe Darbesi (eksik cana göre güçlenen sonraki vuruş), 2 Sıçrayış (atılıp inişte hasar; Avlanana
 *       uzaktan), 3 Pençe Savurma (önündeki yarım daireye hasar).</li>
 *   <li>4 – Puma Biçimi / İnsan Biçimi: form değiştirir; pumanın yetenekleri bunun derecesiyle güçlenir.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → vahsi_cadi}).
 */
@KayitSirasi(64)
@StilAraligi(21100)
public class VahsiCadi extends Champion implements Donusum.Donusen {
	// Görsel stiller (21100-21199; çizimleri istemcide client/efekt/stil/VahsiCadiEfektleri)
	public static final int STIL_VC_MIZRAK = 21101;    // Av Mızrağı (mermi)
	public static final int STIL_VC_KAPAN = 21102;     // Diken Kapanı (varlık, tuzağın üstünde)
	public static final int STIL_VC_PINAR = 21103;     // Yaban Pınarı (varlık)
	public static final int STIL_VC_AV = 21104;        // Avlanan işareti (varlık)
	public static final int STIL_VC_PENCE = 21105;     // Pençe Darbesi / Savurma izi (patlama)
	public static final int STIL_VC_INIS = 21106;      // Sıçrayış inişi (patlama)
	public static final int STIL_VC_DONUSUM = 21107;   // dönüşüm (varlık)

	/** Görünüş bayrağı: puma formu (model dosyası ikinci biçime, tam modele geçer). */
	public static final int BAYRAK_PUMA = 0;

	public static final int MIZRAK = 0, KAPAN = 1, PINAR = 2, BICIM = 3;
	public static final int DARBE = 0, SICRAYIS = 1, SAVURMA = 2;
	public static final int INSAN = 0, PUMA = 1;
	public static final String KAPAN_TURU = "vc_kapan";

	public VahsiCadi() {
		super("vahsi_cadi", "Nidalee");
	}

	static final class Veri implements Donusum.Sahibi {
		final Donusum donusum = new Donusum();
		/** Avlanan hedefler: kimlik → bitiş (oyun tick'i). */
		final Map<UUID, Long> avlanan = new HashMap<>();
		/** Pençe Darbesi'nin kalan süresi (tick; 0 = hazır değil). */
		int darbeTick;
		/** Sıçrayışın beklemesi bir sonraki tick'te kısalır (öldürme / Avlanana sıçrama). */
		boolean kisaSicrayis;
		/** Testler: Avlanan işaretleme sayısı. */
		int isaret;

		@Override
		public Donusum donusum() {
			return donusum;
		}
	}

	private static final Donusum.Tanim TANIM = new Donusum.Tanim(new double[] {525, 125}, true, BAYRAK_PUMA);

	@Override
	public Donusum.Tanim donusumTanimi() {
		var v = lol();
		return v == null ? TANIM : new Donusum.Tanim(new double[] {v.sayi("menzil"), v.sayi("pumaMenzil")}, true, BAYRAK_PUMA);
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Mızrak Atışı", "Vahşi Pusu", "İlkel Güdü", "Puma Sureti",
				"Yere Ser", "Atıl", "Pençele", "İnsan Sureti"};
	}

	@Override
	public String rol() {
		return "Orman · Uzak Suikastçı";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Kolaçan", "Çalıda %10 hareket hızı. Mızrak ve kapanın isabet ettiği rakip 4 sn Avlanan olur (açığa çıkar); "
				+ "Avlanan yakında görünürken %30 hareket hızı. İnsanken Avlanan işaretlemek Puma Biçimi'nin beklemesini sıfırlar."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Bir mızrak fırlatırsın: ilk rakibe 70-150 (+%50 YG) büyü hasarı; uzaklıkla %225'e kadar artar. İsabet ettiği rakip Avlanan olur. (6 sn)",
				"Yere görünmez bir kapan kurarsın (1,5 sn'de kurulur, 2 dk kalır); basan rakip 4 sn'de 40-200 (+%20 YG) büyü hasarı alır ve Avlanan olur. (13-9 sn)",
				"Dostu ya da kendini 50-150 (+%35 YG) iyileştirirsin (eksik cana göre iki katına kadar) ve 7 sn %20-60 saldırı hızı verirsin. (12 sn)",
				"Pumaya dönüşürsün (yakın dövüş, 125 menzil); pumanın yetenekleri bunun derecesiyle güçlenir. 1. seviyede açıktır. (3 sn)",
				"Puma: sonraki normal vuruş (10 sn) +75 menzil ve 5-80 (+%75 SG) (+%40 YG) büyü hasarı; hedefin eksik canıyla %175'e kadar artar, Avlanana %30 fazla. (6 sn)",
				"Puma: ileri sıçrarsın (Avlanana iki kat uzaktan); indiğin yerde 50-170 (+%50 bonus SG) (+%30 YG) büyü hasarı. Öldürünce ya da Avlanana sıçrayınca bekleme 3-1,5 sn. (6 sn)",
				"Puma: önündeki yarım daireye pençe savurursun: 70-250 (+%70 bonus SG) (+%55 YG) büyü hasarı. (6 sn)",
				"İnsana dönersin (uzak, 525 menzil). (3 sn)",
		};
	}

	// --- Form ----------------------------------------------------------------------------------------------------------------

	private static int form(PlayerState durum) {
		Donusum d = Donusum.of(durum);
		return d == null ? INSAN : d.form();
	}

	@Override
	public void formDegisti(ServerPlayer oyuncu, PlayerState durum, int eski, int yeni) {
		Veri v = durum.veri();
		v.darbeTick = 0;
		GorselEfekt.varlik(oyuncu.level(), STIL_VC_DONUSUM, oyuncu, yeni, 12);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), yeni == PUMA ? SoundEvents.RAVAGER_ROAR : SoundEvents.ALLAY_ITEM_TAKEN,
				SoundSource.PLAYERS, 0.7F, yeni == PUMA ? 1.3F : 1.2F);
	}

	// --- Avlanan -------------------------------------------------------------------------------------------------------------

	private static boolean avlanabilir(LivingEntity e) {
		return e instanceof ServerPlayer || e instanceof Kukla || OrmanYavrusu.canavarMi(e);
	}

	/** Hedefi Avlanan yap (açığa çıkar); insanken dönüşümün beklemesini sıfırla. */
	private void isaretle(ServerPlayer oyuncu, PlayerState durum, LivingEntity e) {
		if (!avlanabilir(e) || !e.isAlive() || durum.statlar == null) return;
		Veri v = durum.veri();
		int sure = (int) Math.round(durum.statlar.veri.pasif.d("avSure") * 20);
		v.avlanan.put(e.getUUID(), oyuncu.level().getGameTime() + sure);
		v.isaret++;
		String takim = Takimlar.takimi(oyuncu);
		if (takim != null) EkGorus.aciga(takim, e, Mac.oyunSuresi() + sure);
		GorselEfekt.varlik(oyuncu.level(), STIL_VC_AV, e, 1, sure);
		if (form(durum) == INSAN) durum.sayaclar[BICIM] = 0;
	}

	/** Avlanan mı (süresi dolmamış)? */
	public static boolean avlananMi(ServerPlayer oyuncu, PlayerState durum, LivingEntity e) {
		if (e == null || !(durum.veri() instanceof Veri v)) return false;
		Long b = v.avlanan.get(e.getUUID());
		return b != null && b >= oyuncu.level().getGameTime() && e.isAlive();
	}

	// --- Gösterge, kullanım --------------------------------------------------------------------------------------------------

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return nisanFormda(slot, Donusum.istemciFormu(this));
	}

	@Override
	public Nisan nisan(int slot, PlayerState durum) {
		return nisanFormda(slot, form(durum));
	}

	private Nisan nisanFormda(int slot, int form) {
		if (form == INSAN) {
			return switch (slot) {
				case MIZRAK -> Nisan.cizgi(lolBlok(MIZRAK, "menzil"), lolBlok(MIZRAK, "genislik"));
				case KAPAN -> Nisan.alan(lolBlok(KAPAN, "menzil"), lolBlok(KAPAN, "tetikYaricap") + 0.5);
				case PINAR -> Nisan.dost(lolBlok(PINAR, "menzil"));
				default -> Nisan.YOK;
			};
		}
		return switch (slot) {
			case SICRAYIS -> Nisan.yon(lolBlok(Donusum.VERI_BASI + SICRAYIS, "menzil"));
			case SAVURMA -> Nisan.cevre(lolBlok(Donusum.VERI_BASI + SAVURMA, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case 0 -> 6 * 20;
			case 1 -> 11 * 20;
			case 2 -> 12 * 20;
			case 3 -> 3 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == SICRAYIS && form(durum) == PUMA;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		if (durum.statlar == null) return false;
		Veri v = durum.veri();
		if (slot == BICIM) return Donusum.degistir(oyuncu, durum);
		if (form(durum) == INSAN) {
			return switch (slot) {
				case MIZRAK -> mizrak(oyuncu, durum);
				case KAPAN -> kapan(oyuncu, durum);
				case PINAR -> pinar(oyuncu, durum);
				default -> false;
			};
		}
		return switch (slot) {
			case DARBE -> darbe(oyuncu, durum, v);
			case SICRAYIS -> sicrayis(oyuncu, durum, v, yon);
			case SAVURMA -> savurma(oyuncu, durum);
			default -> false;
		};
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		int[] a = new int[4];
		if (durum.veri() instanceof Veri v && form(durum) == PUMA) a[DARBE] = v.darbeTick;
		return a;
	}

	// --- İnsan 1: Av Mızrağı -------------------------------------------------------------------------------------------------

	private boolean mizrak(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(MIZRAK, "menzil"), genislik = durum.blok(MIZRAK, "genislik"), hiz = durum.blok(MIZRAK, "hiz") / 20;
		double hasar = durum.d(MIZRAK, "hasar") + durum.ap() * durum.d(MIZRAK, "apOrani");
		double artis = durum.d(MIZRAK, "uzakArtis"), bas = durum.blok(MIZRAK, "artisBas"), son = durum.blok(MIZRAK, "artisSon");
		Zamanlayici.sonra(oyuncu, Math.max(1, durum.tick(MIZRAK, "gecikme")), () -> {
			if (!oyuncu.isAlive()) return;
			Vec3 yon = oyuncu.getLookAngle();
			Vec3 b = Hedefleme.namlu(oyuncu, 0.6, 0.3, 0.2);
			Mermi.firlat(new Mermi(oyuncu, b, yon, hiz, menzil)
					.genislik(genislik / 2 + 0.25)
					.maksIsabet(1)
					.gorsel(STIL_VC_MIZRAK, 0.5F)
					.isabet((e, m) -> {
						if (e instanceof Yapi) return;
						double oran = Math.max(0, Math.min(1, (m.gidilen() - bas) / Math.max(0.01, son - bas)));
						Hasar.yetenek(oyuncu, e, hasar * (1 + artis * oran), Hasar.Tur.BUYU);
						isaretle(oyuncu, durum, e);
						oyuncu.level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
					}));
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.1F);
		});
		return true;
	}

	// --- İnsan 2: Diken Kapanı -----------------------------------------------------------------------------------------------

	private boolean kapan(ServerPlayer oyuncu, PlayerState durum) {
		Vec3 nokta = Hedefleme.yereNisan(oyuncu, durum.blok(KAPAN, "menzil"));
		Statlar st = durum.statlar;
		int enCok = (int) st.veri.yetenek(KAPAN).d("enCok", Math.max(1, st.derece[BICIM]));
		List<GizliTuzak> eski = GizliTuzak.sahibinkiler(oyuncu.getUUID(), KAPAN_TURU);
		while (eski.size() >= enCok) eski.remove(0).kaldir();
		double tetik = durum.blok(KAPAN, "tetikYaricap") + 0.5;
		double saniyelik = durum.d(KAPAN, "saniyelik") + durum.ap() * durum.d(KAPAN, "apOrani");
		int vurus = (int) Math.round(durum.d(KAPAN, "sure"));
		GizliTuzak.koy(oyuncu, nokta, KAPAN_TURU, durum.tick(KAPAN, "kurulma"), durum.tick(KAPAN, "omur"), tetik,
				(float) durum.d(KAPAN, "can"), 3, 2, STIL_VC_KAPAN, (t, sahip) -> {
					LivingEntity kurban = null;
					for (LivingEntity e : KitleKontrol.alandakiDusmanlar(sahip, t.position(), tetik + 0.6, 2)) {
						if (GizliTuzak.tetikler(e)) {
							kurban = e;
							break;
						}
					}
					if (kurban == null) return;
					LivingEntity k = kurban;
					PlayerState ds = com.kuzencraft.sampiyonlar.champion.AbilityManager.durumVarsa(sahip, this);
					if (ds != null) isaretle(sahip, ds, k);
					for (int i = 1; i <= vurus; i++) {
						Zamanlayici.sonra(sahip, i * 20, () -> {
							if (k.isAlive()) Hasar.yetenek(sahip, k, saniyelik, Hasar.Tur.BUYU);
						});
					}
				});
		oyuncu.level().playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	// --- İnsan 3: Yaban Pınarı -----------------------------------------------------------------------------------------------

	private boolean pinar(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(PINAR, "menzil"));
		LivingEntity h = hedef == null ? oyuncu : hedef;
		double eksik = 1 - h.getHealth() / Math.max(1, h.getMaxHealth());
		double iyilesme = (durum.d(PINAR, "iyilesme") + durum.ap() * durum.d(PINAR, "apOrani")) * (1 + eksik);
		Destek.iyilestir(h, (float) iyilesme);
		Statlar hs = Hasar.statlar(h);
		if (hs != null) hs.geciciEkle("saldiriHizi", "vc_pinar", durum.d(PINAR, "saldiriHizi"), durum.tick(PINAR, "sure"), oyuncu.level().getGameTime());
		GorselEfekt.varlik(oyuncu.level(), STIL_VC_PINAR, h, 1, 25);
		oyuncu.level().playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.3F);
		return true;
	}

	// --- Puma 1: Pençe Darbesi -----------------------------------------------------------------------------------------------

	private boolean darbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.darbeTick = durum.tick(DARBE, "sure");
		durum.statlar.sonrakiSaldiri = 0; // vuruş zamanlayıcısı sıfırlanır
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.8F, 1.5F);
		return true;
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return durum.veri() instanceof Veri v && v.darbeTick > 0 && form(durum) == PUMA ? durum.blok(DARBE, "ekMenzil") : 0;
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return ekSaldiriMenzili(oyuncu, durum, null);
	}

	/** Pençe Darbesi'nin hasarı (eksik cana ve Avlanana göre). */
	double darbeHasari(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		double h = durum.d(DARBE, "hasar") + durum.ad() * durum.d(DARBE, "adOrani") + durum.ap() * durum.d(DARBE, "apOrani");
		double eksikYuzde = (1 - hedef.getHealth() / Math.max(1, hedef.getMaxHealth())) * 100;
		h *= 1 + Math.min(durum.d(DARBE, "enCokArtis"), eksikYuzde * durum.d(DARBE, "eksikCarpan") / 100);
		if (avlananMi(oyuncu, durum, hedef)) h *= durum.d(DARBE, "avCarpan");
		return h;
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (form(durum) != PUMA || v.darbeTick <= 0 || hedef instanceof Yapi) return;
		v.darbeTick = 0;
		Hasar.procHasar(oyuncu, hedef, darbeHasari(oyuncu, durum, hedef), Hasar.Tur.BUYU);
		GorselEfekt.patlama(oyuncu.level(), STIL_VC_PENCE, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.0, 7);
		oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	// --- Puma 2: Sıçrayış ----------------------------------------------------------------------------------------------------

	private boolean sicrayis(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yon) {
		double menzil = durum.blok(SICRAYIS, "menzil"), avMenzil = durum.blok(SICRAYIS, "avMenzil");
		// Nişangâhtaki Avlanan (iki kat uzaktan) varsa ona, yoksa bakış / yürüyüş yönüne
		LivingEntity av = Hedefleme.nisangahtaki(oyuncu, avMenzil, e -> avlananMi(oyuncu, durum, e));
		Vec3 nokta;
		if (av != null) {
			nokta = av.position();
			v.kisaSicrayis = true;
		} else {
			Vec3 y = yon.lengthSqr() > 1.0E-4 ? yon : Hedefleme.duzBakis(oyuncu);
			nokta = oyuncu.position().add(y.normalize().scale(menzil));
		}
		double r = durum.blok(SICRAYIS, "yaricap");
		double hasar = durum.d(SICRAYIS, "hasar") + durum.bonusAd() * durum.d(SICRAYIS, "bonusAdOrani") + durum.ap() * durum.d(SICRAYIS, "apOrani");
		double hiz = durum.d(SICRAYIS, "mcHiz");
		int maks = (int) Math.ceil(oyuncu.position().distanceTo(nokta) / hiz) + 4;
		boolean basladi = Hareket.atil(oyuncu, nokta, hiz, maks, k -> {
			ServerLevel level = oyuncu.level();
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 3)) {
				if (!(e instanceof Yapi)) Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			}
			GorselEfekt.patlama(level, STIL_VC_INIS, oyuncu.position().add(0, 0.15, 0), r, 9);
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 0.9F, 1.4F);
		}, null);
		if (!basladi) {
			v.kisaSicrayis = false;
			return false;
		}
		return true;
	}

	// --- Puma 3: Pençe Savurma -----------------------------------------------------------------------------------------------

	private boolean savurma(ServerPlayer oyuncu, PlayerState durum) {
		double r = durum.blok(SAVURMA, "yaricap"), yarimAci = Math.toRadians(durum.d(SAVURMA, "aci") / 2);
		double hasar = durum.d(SAVURMA, "hasar") + durum.bonusAd() * durum.d(SAVURMA, "bonusAdOrani") + durum.ap() * durum.d(SAVURMA, "apOrani");
		Zamanlayici.sonra(oyuncu, Math.max(1, durum.tick(SAVURMA, "gecikme")), () -> {
			if (!oyuncu.isAlive()) return;
			Vec3 bakis = Hedefleme.duzBakis(oyuncu);
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r + 0.5, 3)) {
				if (e instanceof Yapi) continue;
				Vec3 d = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
				if (d.lengthSqr() > 1.0E-4 && Math.acos(Math.max(-1, Math.min(1, d.normalize().dot(bakis)))) > yarimAci + 0.05) continue;
				Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			}
			GorselEfekt.patlama(oyuncu.level(), STIL_VC_PENCE, oyuncu.position().add(bakis.scale(r * 0.5)).add(0, 0.9, 0), r * 0.6, 8);
			oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 1.3F);
		});
		return true;
	}

	// --- Tick, ölüm ----------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		Statlar st = durum.statlar;
		if (st == null) return;
		if (v.darbeTick > 0) v.darbeTick--;
		if (v.kisaSicrayis && form(durum) == PUMA) {
			v.kisaSicrayis = false;
			int kisa = (int) Math.round(durum.d(SICRAYIS, "kisaBekleme") * 20);
			if (durum.sayaclar[SICRAYIS] > kisa) {
				durum.sayaclar[SICRAYIS] = kisa;
				durum.maksSayaclar[SICRAYIS] = Math.max(kisa, 1);
			}
		}
		long simdi = oyuncu.level().getGameTime();
		v.avlanan.values().removeIf(b -> b < simdi);
		// Pusu: Avlanan yakında görünürken %30, çalıda %10
		double hiz = 0;
		if (!v.avlanan.isEmpty()) {
			double r = LolVeri.blok(st.veri.pasif.d("avMenzil"));
			for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 6)) {
				if (avlananMi(oyuncu, durum, e)) {
					hiz = st.veri.pasif.d("avHiz");
					break;
				}
			}
		}
		if (hiz == 0 && Cali.icinde(oyuncu)) hiz = st.veri.pasif.d("caliHiz");
		if (hiz > 0) st.geciciEkle("hareket", "vc_pusu", hiz, 2, simdi);
	}

	/** Puma formunda öldürmek Sıçrayış'ın beklemesini kısaltır. */
	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p)) return;
		PlayerState s = com.kuzencraft.sampiyonlar.champion.AbilityManager.durumVarsa(p, this);
		if (s != null && form(s) == PUMA && s.veri() instanceof Veri v) v.kisaSicrayis = true;
	}

	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		v.darbeTick = 0;
		v.kisaSicrayis = false;
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		GizliTuzak.sahibininkileriKaldir(oyuncu.getUUID());
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		for (ServerPlayer p : oyuncular) GizliTuzak.sahibininkileriKaldir(p.getUUID());
	}

	@Override
	public com.kuzencraft.sampiyonlar.mac.BotKurali botKurali() {
		return new VahsiCadiBotu();
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	/** Avlanan işaretleme sayısı. */
	public static int isaretSayisi(PlayerState durum) {
		return durum.veri() instanceof Veri v ? v.isaret : 0;
	}
}
