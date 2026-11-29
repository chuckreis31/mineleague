package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanama;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.OrmanYavrusu;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kanlı Balta (Kanlı Balta esinli): dev baltasıyla düşmanlarını kanatan, kanayan hedefleri infaz eden savaş lordu.
 * <ul>
 *   <li>Z – Kıyım: 0,75 sn sonra baltayı çevresinde savurur: dış halkadakiler 50-170 (+%100-140 SG) fiziksel ve kanar, iç
 *       halkadakiler %35. Bıçağın vurduğu her şampiyon/büyük canavar için eksik canının %17'si (en çok 3) kadar iyileşirsin.</li>
 *   <li>X – Sakatlayan Vuruş: sonraki normal vuruşun (4 sn) +25 menzil kazanır, %140-160 SG vurur ve 1 sn %90 yavaşlatır; saldırı sayacını
 *       sıfırlar. Öldürürse bekleme yarıya iner, mana geri gelir.</li>
 *   <li>C – Yakalama: pasif %20-40 zırh delme. Etkin: 0,25 sn sonra önündeki 50° konideki (7,6 blok) düşmanları önüne çeker,
 *       1 sn %40 yavaşlatır.</li>
 *   <li>V – Nox Giyotini: düşman şampiyona sıçrayıp baltayı indirir: 125-375 (+%75 bonus SG) gerçek hasar, hedefteki her
 *       kanama yığını için +%20. Öldürürse bekleme sıfırlanır (20 sn içinde tekrar kullanılabilir; 3. derecede kalıcı),
 *       yakındaki minyon/canavarlar 3 sn korkar ve giderek %99'a kadar yavaşlar.</li>
 *   <li>Pasif – Kanama: vuruşlar ve hasar veren yetenekler 5 sn kanatır (en çok 5 yığın; 1,25 sn'de bir yığın başı 3,25-7,5
 *       +%7,5 bonus SG fiziksel). Bir şampiyonda 5 yığına ulaşınca Nox Kudreti: 5 sn +30-230 SG, vuruşların doğrudan 5 yığın.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kanli_balta}).
 */
@KayitSirasi(18)
@StilAraligi(1800)
public class KanliBalta extends Champion {
	// Görsel stiller (1800-1899; çizimleri istemcide client/efekt/stil/KanliBaltaEfektleri)
	public static final int STIL_BA_KANAMA = 1801;      // kanayan hedef: boyut = yığın; damlalar, 5'te başta kızıl balta (varlık)
	public static final int STIL_BA_SAVURUS = 1802;     // Kıyım: çevrede dönen dev balta hilali + kan halkası (patlama, boyut = yarıçap)
	public static final int STIL_BA_HAZIRLIK = 1803;    // Kıyım hazırlığı: yerde daralan kızıl halka, kalkan balta (varlık, boyut = yarıçap)
	public static final int STIL_BA_SAKAT = 1804;       // balta darbesi: çapraz kızıl kesik (patlama)
	public static final int STIL_BA_CEKIS = 1805;       // Yakalama: hedefe uzanan balta kancası (bağ)
	public static final int STIL_BA_CEKIS_ISIN = 1806;  // Yakalama: koni boyunca geri savrulan balta izi (ışın)
	public static final int STIL_BA_GIYOTIN = 1807;     // Nox Giyotini: gökten inen dev balta (sütun)
	public static final int STIL_BA_KUDRET = 1808;      // Nox Kudreti: ayakta kızıl alev halkası, gövdede kan aurası (varlık)
	public static final int STIL_BA_SAKAT_HAZIR = 1809; // Sakatlayan Vuruş hazır: elde kızıl parıltı (varlık)

	private static final int KIYIM = 0, SAKAT = 1, YAKALA = 2, GIYOTIN = 3;
	/** 3B model: Sakatlayan Vuruş'un güçlenen vuruşunun klibi ({@code ModelAnimasyon.OZEL + n}; istemcide KanliBaltaModeli). */
	public static final int ANIM_SAKAT = 0;
	/** Kanama yığınlarının adı (Kanama kütüphanesi). */
	public static final String KANAMA = "kb_kanama";

	public KanliBalta() {
		super("kanli_balta", "Kanlı Balta");
	}

	static final class Veri {
		int qKalan, qGorsel;
		int wKalan, wGorsel;
		boolean wVurus;
		int eKalan, eKilit;
		Vec3 eYon;
		LivingEntity rHedef, rSonHedef;
		int rKalan, rPencere, rOlumKontrol;
		long rIlk;
		int rTamBekleme;
		int kudretKalan, kudretGorsel;
		// Giyotin öldürünce korkan minyon/canavarlar: korku boyunca yavaşlama giderek artar
		final java.util.List<LivingEntity> korkanlar = new java.util.ArrayList<>();
		int korkuKalan, korkuToplam;
		ServerLevel level;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Biçen Çember", "Topallatan Darbe", "Balta Kancası", "Son Savuruş"};
	}

	@Override
	public String rol() {
		return "Dövüşçü · Üst koridor";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Sızan Yara",
				"Vuruşların ve hasar veren yeteneklerin 5 sn kanatır (en çok 5 yığın): 1,25 sn'de bir yığın başı 3,25-7,5 (+%7,5 bonus SG) "
						+ "fiziksel. Bir şampiyonu 5 yığına ulaştırınca Kan Kızgınlığı: 5 sn +30-230 SG ve her vuruşun doğrudan 5 yığın."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"0,75 sn sonra baltanı çevrende savurursun: dış halkadakiler 50-170 (+%100-140 SG) fiziksel alır ve kanar, iç "
						+ "halkadakiler %35. Bıçağın vurduğu her şampiyon için eksik canının %17'si kadar iyileşirsin (en çok 3). (9-4 sn)",
				"Sonraki normal vuruşun (4 sn) +25 menzil kazanır, %140-160 SG vurur ve 1 sn %90 yavaşlatır; saldırı sayacını sıfırlar. Öldürürse bekleme "
						+ "yarıya iner, mana geri gelir. (5 sn)",
				"Pasif: %20-40 zırh delme. Etkin: 0,25 sn sonra önündeki 50° konideki düşmanları önüne çekersin; 1 sn %40 "
						+ "yavaşlarlar. (26-16 sn)",
				"Düşman şampiyona sıçrayıp baltanı indirirsin: 125-375 (+%75 bonus SG) gerçek hasar, her kanama yığını için +%20. "
						+ "Öldürürsen bekleme sıfırlanır: 20 sn içinde tekrar kullanabilirsin (3. derecede kalıcı); yakındaki minyon ve "
							+ "canavarlar 3 sn korkar, giderek %99'a kadar yavaşlar. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case KIYIM -> Nisan.cevre(lolBlok(KIYIM, "yaricap"));
			case YAKALA -> Nisan.cevre(lolBlok(YAKALA, "menzil"));
			case GIYOTIN -> Nisan.hedef(lolBlok(GIYOTIN, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case KIYIM -> 4 * 20;
			case SAKAT -> 5 * 20;
			case YAKALA -> 16 * 20;
			case GIYOTIN -> 80 * 20;
			default -> 0;
		};
	}

	@Override
	public int bekleme(int slot, PlayerState durum) {
		int b = super.bekleme(slot, durum);
		if (slot != GIYOTIN) return b;
		Veri v = durum.veri();
		long simdi = v.level == null ? 0 : v.level.getGameTime();
		if (v.rPencere > 0) {
			// Sıfırlama penceresinde tekrar kullanım: bekleme ilk kullanımdan beri geçen süre kadar kısa (LoL)
			v.rPencere = 0;
			return (int) Math.max(1, v.rTamBekleme - (simdi - v.rIlk));
		}
		v.rIlk = simdi;
		v.rTamBekleme = b;
		return b;
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). R (wiki Kanlı Balta: "disabled while grounded or rooted even if Kanlı Balta is in the range in which he does not leap"). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == GIYOTIN;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		v.level = oyuncu.level();
		// Kıyım savrulurken Yakalama/Giyotin yok; Yakalama sonrası 0,4 sn de öyle
		if ((slot == YAKALA || slot == GIYOTIN) && (v.qKalan > 0 || v.eKilit > 0 || v.eKalan > 0)) return false;
		if (v.rHedef != null) return false;
		return switch (slot) {
			case KIYIM -> kiyim(oyuncu, durum, v);
			case SAKAT -> sakat(oyuncu, durum, v);
			case YAKALA -> yakala(oyuncu, durum, v);
			case GIYOTIN -> giyotin(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Kanama / Nox Kudreti ----------------------------------------------------------------------------------

	/** Hedefi kanatır (yığın ekler). Hasar vermiş olması gerekir; yapılar kanamaz. */
	private void kanat(ServerPlayer oyuncu, PlayerState durum, LivingEntity h, int adet) {
		if (durum.statlar == null || !h.isAlive() || h instanceof Yapi) return;
		Veri v = durum.veri();
		var p = durum.statlar.veri.pasif;
		int maks = (int) p.d("maksYigin");
		boolean kudret = v.kudretKalan > 0;
		double tik = LolVeri.seviyeArasi(p.d("tikHasari", 1), p.d("tikHasari", 2), durum.statlar.seviye)
				+ durum.bonusAd() * p.d("bonusAdOrani");
		if (OrmanYavrusu.canavarMi(h)) tik *= p.d("canavarCarpani");
		int sure = (int) Math.round(p.d("sure") * 20), aralik = (int) Math.round(p.d("aralik") * 20);
		int yeni = Kanama.uygula(oyuncu, h, KANAMA, kudret ? maks : adet, maks, sure, aralik, tik, Hasar.Tur.FIZIKSEL,
				STIL_BA_KANAMA);
		if (!kudret && yeni >= maks && Katilim.sampiyonMu(h)) kudretVer(oyuncu, durum, v);
	}

	private void kudretVer(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		var p = durum.statlar.veri.pasif;
		int sure = (int) Math.round(p.d("gucSure") * 20);
		double ad = LolVeri.seviyeArasi(p.d("gucAd", 1), p.d("gucAd", 2), durum.statlar.seviye);
		durum.statlar.geciciEkle("ad", "kb_kudret", ad, sure, oyuncu.level().getGameTime());
		v.kudretKalan = sure;
		if (v.kudretGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.kudretGorsel, oyuncu.position());
		v.kudretGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_BA_KUDRET, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.8F, 1.3F);
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.kanli_balta.nox_kudreti"));
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (v.wVurus) {
			v.wVurus = false;
			if (hedef.isAlive()) {
				KitleKontrol.yavaslat(hedef, durum.tick(SAKAT, "yavasSure"), durum.d(SAKAT, "yavas"));
			} else if (!(hedef instanceof Yapi)) {
				// Öldürdü: bekleme yarıya, mana iade
				int yarim = (int) Math.round(durum.maksSayaclar[SAKAT] * durum.d(SAKAT, "iadeOrani"));
				durum.sayaclar[SAKAT] = Math.max(0, durum.sayaclar[SAKAT] - yarim);
				if (durum.statlar != null) {
					durum.statlar.mana = Math.min(durum.statlar.maxMana(), durum.statlar.mana + durum.d(SAKAT, "mana"));
				}
			}
			GorselEfekt.patlama(oyuncu.level(), STIL_BA_SAKAT, hedef.position().add(0, hedef.getBbHeight() * 0.55, 0), 1.4, 8);
			oyuncu.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.4F);
		}
		kanat(oyuncu, durum, hedef, 1);
	}

	// --- Z: Kıyım ------------------------------------------------------------------------------------------------------

	private boolean kiyim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qKalan > 0) return false;
		v.qKalan = Math.max(1, durum.tick(KIYIM, "gecikme"));
		v.qGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_BA_HAZIRLIK, oyuncu, durum.blok(KIYIM, "yaricap"), v.qKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	private void savur(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(KIYIM, "yaricap"), ic = durum.blok(KIYIM, "icYaricap");
		double hasar = durum.d(KIYIM, "hasar") + durum.ad() * durum.d(KIYIM, "adOrani");
		int iyilestiren = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r + 0.3, 2.5)) {
			double uz = Math.hypot(e.getX() - oyuncu.getX(), e.getZ() - oyuncu.getZ());
			boolean bicak = uz > ic;
			float kayip = Hasar.yetenek(oyuncu, e, bicak ? hasar : hasar * durum.d(KIYIM, "sapCarpani"), Hasar.Tur.FIZIKSEL);
			if (!bicak || kayip <= 0) continue;
			kanat(oyuncu, durum, e, 1);
			if (Katilim.sampiyonMu(e) || OrmanYavrusu.canavarMi(e)) iyilestiren++;
			GorselEfekt.patlama(level, STIL_BA_SAKAT, e.position().add(0, e.getBbHeight() * 0.55, 0), 1.0, 6);
		}
		int n = Math.min(iyilestiren, (int) durum.d(KIYIM, "maksIyilesmeHedef"));
		if (n > 0) {
			double eksik = oyuncu.getMaxHealth() - oyuncu.getHealth();
			Destek.iyilestir(oyuncu, (float) (eksik * durum.d(KIYIM, "iyilesme") * n));
		}
		GorselEfekt.patlama(level, STIL_BA_SAVURUS, oyuncu.position().add(0, 1.0, 0), r, 9);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.2F, 0.5F);
	}

	// --- X: Sakatlayan Vuruş ---------------------------------------------------------------------------------------------

	private boolean sakat(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.wKalan = durum.tick(SAKAT, "sure");
		if (durum.statlar != null) durum.statlar.sonrakiSaldiri = 0; // saldırı sayacı sıfırlanır
		wMenzil(durum, v);
		if (v.wGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_BA_SAKAT_HAZIR, oyuncu, 1, v.wKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		return v.qKalan <= 0 && v.eKilit <= 0; // Kıyım savrulurken ve Yakalama sonrası vuruş yok
	}

	@Override
	public double saldiriCarpani(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		Veri v = durum.veri();
		if (v.wKalan <= 0 || hedef instanceof Yapi) return 1;
		v.wKalan = 0;
		v.wVurus = true;
		// 3B model: düz vuruşun klibi yerine ağır indirme (aynı tıkta yayınlanan düz vuruş klibinin yerine geçer)
		com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.yayinla(oyuncu, com.kuzencraft.sampiyonlar.champion.ModelAnimasyon.OZEL + ANIM_SAKAT, 0);
		wMenzil(durum, v);
		if (v.wGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
		v.wGorsel = 0;
		return 1 + durum.d(SAKAT, "adOrani");
	}

	/** Sakatlayan Vuruş hazırken sonraki vuruşa ek menzil (LoL: +25 birim). */
	private static void wMenzil(PlayerState durum, Veri v) {
		if (durum.statlar != null) durum.statlar.kaliciAyarla("menzil", "kb_w", v.wKalan > 0 ? durum.d(SAKAT, "menzilEk") : 0);
	}

	// --- C: Yakalama ---------------------------------------------------------------------------------------------------

	private boolean yakala(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		v.eYon = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		v.eKalan = Math.max(1, durum.tick(YAKALA, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F);
		return true;
	}

	private void cek(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(YAKALA, "menzil");
		double yariAci = Math.toRadians(durum.d(YAKALA, "aci") / 2);
		Vec3 yon = v.eYon;
		// Hedefler Kanlı Balta'nın önüne (geri sekme mesafesi) çekilir
		// (1,2 blok alt sınır: hedef gövdesi Kanlı Balta'nın içine girmesin; çekiş hızı 1,3 blok/tick: LoL'de çekiş hızı verisi yok)
		Vec3 varis = oyuncu.position().add(yon.scale(Math.max(1.2, durum.blok(YAKALA, "geriSekme"))));
		int cekilen = 0;
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), menzil + 0.5, 3)) {
			Vec3 fark = new Vec3(e.getX() - oyuncu.getX(), 0, e.getZ() - oyuncu.getZ());
			if (fark.lengthSqr() > 1.0E-4 && Math.acos(Math.max(-1, Math.min(1, fark.normalize().dot(yon)))) > yariAci + 0.05) continue;
			cekilen++;
			int yavasSure = durum.tick(YAKALA, "yavasSure");
			double yavas = durum.d(YAKALA, "yavas");
			GorselEfekt.bag(level, STIL_BA_CEKIS, oyuncu, e, 0.3, 8);
			Hareket.surukle(e, varis, durum.d(YAKALA, "mcCekisHizi"), durum.tick(YAKALA, "mcCekisSure"), k -> KitleKontrol.yavaslat(k, yavasSure, yavas), p -> {});
		}
		v.eKilit = durum.tick(YAKALA, "kilit");
		Vec3 bas = oyuncu.position().add(0, 1.0, 0);
		GorselEfekt.isin(level, STIL_BA_CEKIS_ISIN, bas.add(yon.scale(menzil)), bas, 1.2, 7);
		if (cekilen > 0) {
			level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.PLAYERS, 1.0F, 0.7F);
		}
	}

	// --- V: Nox Giyotini -----------------------------------------------------------------------------------------------

	private boolean giyotin(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(GIYOTIN, "menzil");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil + 1,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && Katilim.sampiyonMu(e));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.dusman_sampiyon_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
			return false;
		}
		v.rHedef = hedef;
		v.rKalan = Math.max(1, durum.tick(GIYOTIN, "gecikme"));
		// Sıçrama: gecikme süresince hedefe varacak hızla; zaten bitişikse sıçramaz (MC uyarlaması, LoL sayısı değil)
		if (oyuncu.distanceTo(hedef) > 2.2) {
			Hareket.atil(oyuncu, hedef, Math.max(0.6, oyuncu.distanceTo(hedef) / v.rKalan), v.rKalan + 2, k -> {}, p -> {});
		}
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.9F, 0.9F);
		return true;
	}

	private void indir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.rHedef;
		v.rHedef = null;
		if (h == null || !h.isAlive() || !KitleKontrol.dusmanMi(oyuncu, h) || oyuncu.distanceTo(h) > durum.blok(GIYOTIN, "menzil") + 3) return;
		ServerLevel level = oyuncu.level();
		int yigin = Kanama.yigin(h, oyuncu, KANAMA);
		double hasar = (durum.d(GIYOTIN, "hasar") + durum.bonusAd() * durum.d(GIYOTIN, "bonusAdOrani"))
				* (1 + durum.d(GIYOTIN, "yiginBasi") * yigin);
		float kayip = Hasar.yetenek(oyuncu, h, hasar, Hasar.Tur.GERCEK);
		if (kayip > 0) kanat(oyuncu, durum, h, 1);
		GorselEfekt.sutun(level, STIL_BA_GIYOTIN, h.position(), 0.7, 7, 14);
		GorselEfekt.patlama(level, STIL_BA_SAKAT, h.position().add(0, h.getBbHeight() * 0.5, 0), 2.2, 10);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 0.5F);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 0.6F);
		v.rOlumKontrol = (int) Math.round(durum.d(GIYOTIN, "olumPayi") * 20) + 1;
		v.rHedef = null;
		olumKontrol(oyuncu, durum, v, h);
	}

	/** Giyotin vurduğu hedef 0,15 sn içinde öldüyse: sıfırlama, Nox Kudreti, yakındaki minyon/canavarlar korkar. */
	private void olumKontrol(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h) {
		v.rSonHedef = h;
		if (h.isAlive() && h.getHealth() > 0) return;
		v.rOlumKontrol = 0;
		if (durum.derece(GIYOTIN) >= 3) {
			durum.sayaclar[GIYOTIN] = 0;
		} else {
			durum.sayaclar[GIYOTIN] = 0;
			v.rPencere = (int) Math.round(durum.d(GIYOTIN, "pencere") * 20);
		}
		kudretVer(oyuncu, durum, v);
		// LoL: yakındaki minyon/canavarlar korkar; korku boyunca yavaşlama giderek %99'a çıkar (tick'te)
		int korku = durum.tick(GIYOTIN, "korku");
		v.korkanlar.clear();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, h.position(), durum.blok(GIYOTIN, "korkuYaricap"), 3)) {
			if (Katilim.sampiyonMu(e)) continue;
			KitleKontrol.korkut(e, oyuncu, korku);
			v.korkanlar.add(e);
		}
		v.korkuKalan = v.korkuToplam = v.korkanlar.isEmpty() ? 0 : korku;
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.sifirlandi", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, 3)));
	}

	// --- Tick ------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		v.level = oyuncu.level();
		if (v.qKalan > 0 && --v.qKalan == 0) {
			v.qGorsel = 0;
			savur(oyuncu, durum, v);
		}
		if (v.wKalan > 0 && --v.wKalan == 0) {
			wMenzil(durum, v);
			if (v.wGorsel > 0) {
				GorselEfekt.bitir(oyuncu.level(), v.wGorsel, oyuncu.position());
				v.wGorsel = 0;
			}
		}
		if (v.eKalan > 0 && --v.eKalan == 0) cek(oyuncu, durum, v);
		if (v.eKilit > 0) {
			v.eKilit--;
			Hareket.hizVer(oyuncu, new Vec3(0, Math.min(0, oyuncu.getDeltaMovement().y), 0));
		}
		if (v.rHedef != null && --v.rKalan <= 0) indir(oyuncu, durum, v);
		if (v.rOlumKontrol > 0 && --v.rOlumKontrol > 0 && v.rSonHedef != null) olumKontrol(oyuncu, durum, v, v.rSonHedef);
		if (v.rPencere > 0 && --v.rPencere == 0) {
			// Pencerede kullanılmadı: kalan bekleme geri gelir
			long gecen = oyuncu.level().getGameTime() - v.rIlk;
			durum.sayaclar[GIYOTIN] = (int) Math.max(0, v.rTamBekleme - gecen);
			durum.maksSayaclar[GIYOTIN] = Math.max(durum.maksSayaclar[GIYOTIN], durum.sayaclar[GIYOTIN]);
		}
		if (v.kudretKalan > 0 && --v.kudretKalan == 0) v.kudretGorsel = 0;
		if (v.korkuKalan > 0) {
			v.korkuKalan--;
			double oran = durum.d(GIYOTIN, "korkuYavas") * (v.korkuToplam - v.korkuKalan) / Math.max(1, v.korkuToplam);
			for (LivingEntity e : v.korkanlar) KitleKontrol.yavaslat(e, 2, oran);
			if (v.korkuKalan == 0) v.korkanlar.clear();
		}
		// Yakalama pasifi: yüzde zırh delme
		if (durum.statlar != null && oyuncu.tickCount % 10 == 0) {
			durum.statlar.kaliciAyarla("yuzdeZirhDelme", "kb_e", durum.statlar.derece[YAKALA] > 0 ? durum.d(YAKALA, "zirhDelme") : 0);
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum != null && durum.statlar != null) {
			durum.statlar.kaliciAyarla("yuzdeZirhDelme", "kb_e", 0);
			durum.statlar.kaliciAyarla("menzil", "kb_w", 0);
			durum.statlar.geciciKaldir("kb_kudret");
		}
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan, v.wKalan, v.eKalan, Math.max(v.rPencere, v.kudretKalan)};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	/** Hedefteki kanama yığını. */
	public static int yigin(ServerPlayer oyuncu, LivingEntity hedef) {
		return Kanama.yigin(hedef, oyuncu, KANAMA);
	}

	/** Nox Kudreti sürüyor mu. */
	public static boolean kudretli(PlayerState durum) {
		Veri v = durum.veri();
		return v.kudretKalan > 0;
	}

	/** Giyotin sıfırlama penceresi (tick). */
	public static int giyotinPenceresi(PlayerState durum) {
		Veri v = durum.veri();
		return v.rPencere;
	}

	/** Sakatlayan Vuruş hazır mı. */
	public static boolean sakatHazir(PlayerState durum) {
		Veri v = durum.veri();
		return v.wKalan > 0;
	}
}
