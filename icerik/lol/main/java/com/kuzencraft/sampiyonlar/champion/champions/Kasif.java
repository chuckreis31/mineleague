package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Kaşif: uzun menzilli mermilerle dürten, ışınlanarak kaçan nişancı-büyücü.
 * <ul>
 *   <li>Pasif – Yükselen Büyü: yetenek isabetleri saldırı hızını artırır (en fazla 5 kez, %10'ar, 6 sn).</li>
 *   <li>1 – Gizemli Atış: hızlı, uzun menzilli mermi. İsabet ederse tüm yeteneklerin bekleme süresi 1,5 sn kısalır.</li>
 *   <li>2 – Büyü Akışı: ilk düşmana yapışan bir küre. Yapışan hedefe sonraki isabetin (yetenek ya da normal) patlatır.</li>
 *   <li>3 – Gizemli Göç: WASD yönüne 7 blok ışınlanır, sonra en yakın düşmana takip eden bir ok atar.</li>
 *   <li>4 – Gizemli Ok: 1 sn şarj, sonra 60 blok giden, herkesi delen dev bir enerji dalgası.</li>
 * </ul>
 */
@KayitSirasi(7)
@StilAraligi(700)
public class Kasif extends Champion {
	// Görsel stiller (700-799; çizimleri istemcide client/efekt/stil/KasifEfektleri)
	// Kaşif (altın / camgöbeği / mor)
	public static final int STIL_KS_ATIS = 701;         // uzun camgöbeği mermi
	public static final int STIL_KS_KURE = 702;         // altın-mor küre (büyü akışı)
	public static final int STIL_KS_ISARET = 703;       // sarı-yeşil işaret halkası
	public static final int STIL_KS_PATLAMA = 704;      // işaret patlaması
	public static final int STIL_KS_GOC = 705;          // ışınlanma parıltısı
	public static final int STIL_KS_OK = 706;           // takip eden küçük ok
	public static final int STIL_KS_SARJ = 707;         // ulti şarjı
	public static final int STIL_KS_DALGA = 708;        // dev altın hilal dalga

	private static final int ATIS = 0, AKIS = 1, GOC = 2, OK = 3;

	private static final Identifier SALDIRI_HIZI = Sampiyonlar.id("kasif_saldiri_hizi");
	private static final DustParticleOptions ALTIN = new DustParticleOptions(0xFFD34A, 1.1F);
	private static final DustParticleOptions MOR = new DustParticleOptions(0xB07CFF, 1.3F);
	private static final DustParticleOptions MAVI = new DustParticleOptions(0x7FD4FF, 1.0F);

	// Sayılar LoL verisinden (data/sampiyonlar/lol_degerleri.json)

	/** Yükselen Büyü pasif değeri (json "pasif"). */
	private static double pasif(String anahtar) {
		return com.kuzencraft.sampiyonlar.stat.LolVeri.get("kasif").pasif.d(anahtar);
	}

	public Kasif() {
		super("kasif", "Kaşif");
	}

	static final class Veri {
		int buyuYuk;
		int buyuSure;
		final Map<LivingEntity, Integer> akisIsaretleri = new HashMap<>();
		/** İşaretin istemci görseli (patlayınca erken bitirmek için). */
		final Map<LivingEntity, Integer> isaretGorselleri = new HashMap<>();
		int okSarj;
		Vec3 okYon;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Pusula Oku", "İz Mührü", "Harita Atlayışı", "Sefer Dalgası"};
	}

	@Override
	public String rol() {
		return "Nişancı · Büyücü";
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Enerji mermisi: 20-120 (+%130 SG, +%40 YG) fiziksel. İsabet ederse tüm beklemeler 1,5 sn azalır. (5,5-4,5 sn)",
				"Yapışan küre (4 sn). Sonraki isabetin patlatır: 80-300 (+%100 bonus SG, +%90 YG) büyü; yetenekle patlatırsan mana geri gelir. (8 sn)",
				"8,5 blok ışınlanırsın, en yakın düşmana ok: 80-280 (+%60 bonus SG, +%75 YG) büyü. (26-14 sn)",
				"1 sn şarj, duvarlardan geçen küresel dalga: 350-750 (+%100 bonus SG, +%110 YG) büyü. (120-90 sn)",
		};
	}

	@Override
	public String[] pasif() {
		return new String[] {"Macera Kıvılcımı",
				"Her yetenek isabeti saldırı hızını %10 artırır (en fazla 5 kez, 6 sn). Barın solunda görünür."};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case 0 -> Nisan.cizgi(lolBlok(0, "menzil"), lolBlok(0, "genislik"));
			case 1 -> Nisan.cizgi(lolBlok(1, "menzil"), lolBlok(1, "genislik"));
			case 2 -> Nisan.yon(lolBlok(2, "menzil")).duvarAsan();
			case 3 -> Nisan.cizgi(40, lolBlok(3, "genislik")).haritada(lolBlok(3, "mcMenzil")); // 40 blok: gösterge boyu (küresel ulti)
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case ATIS -> 4 * 20;
			case AKIS -> 8 * 20;
			case GOC -> 16 * 20;
			case OK -> 60 * 20;
			default -> 0;
		};
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). E ışınlanma (wiki Blink). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot == GOC;
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case ATIS -> gizemliAtis(oyuncu, durum, v);
			case AKIS -> buyuAkisi(oyuncu, durum, v);
			case GOC -> gizemliGoc(oyuncu, durum, v, yon);
			case OK -> {
				v.okSarj = Math.max(1, durum.tick(OK, "gecikme"));
				v.okYon = Hedefleme.duzBakis(oyuncu); // harita boyu: yatay gider (minimap önizlemesindeki yol)
				GorselEfekt.patlama(oyuncu.level(), STIL_KS_SARJ, oyuncu.getEyePosition().add(v.okYon.scale(1.8)).add(0, -0.3, 0), 1.0, v.okSarj);
				oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.2F, 0.6F);
				yield true;
			}
			default -> false;
		};
	}

	/** Yetenek isabeti: hasar, Büyü Akışı patlatma (yetenekle: mana iadesi), pasif yük. @param slot hangi yetenek (mana iadesi için) */
	private void isabet(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h, double hasar,
			com.kuzencraft.sampiyonlar.stat.Hasar.Tur tur, int slot) {
		AbilityManager.ekHasar(oyuncu, h, hasar, tur);
		if (akisPatlat(oyuncu, durum, v, h) && durum.statlar != null) {
			// LoL: yetenekle patlatınca 60 + o yeteneğin mana bedeli geri gelir
			var st = durum.statlar;
			st.mana = Math.min(st.maxMana(), st.mana + durum.d(AKIS, "manaIadesi")
					+ com.kuzencraft.sampiyonlar.stat.StatMotoru.manaBedeli(durum, slot));
		}
		v.buyuYuk = Math.min((int) pasif("enFazla"), v.buyuYuk + 1);
		v.buyuSure = (int) Math.round(pasif("sure") * 20);
		saldiriHiziAyarla(durum, v);
	}

	/** @return işaret patladıysa true */
	private boolean akisPatlat(ServerPlayer oyuncu, PlayerState durum, Veri v, LivingEntity h) {
		if (v.akisIsaretleri.remove(h) == null) return false;
		AbilityManager.ekHasar(oyuncu, h, durum.d(AKIS, "hasar") + durum.bonusAd() * durum.d(AKIS, "bonusAdOrani")
				+ durum.ap() * durum.d(AKIS, "apOrani"), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
		ServerLevel level = oyuncu.level();
		Integer gorsel = v.isaretGorselleri.remove(h);
		if (gorsel != null) GorselEfekt.bitir(level, gorsel, h.position());
		GorselEfekt.patlama(level, STIL_KS_PATLAMA, h.getBoundingBox().getCenter(), 1.8, 9);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, 0.9F);
		return true;
	}

	// --- 1: Gizemli Atış ------------------------------------------------------------------------

	private boolean gizemliAtis(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double hasar = durum.d(ATIS, "hasar") + durum.ad() * durum.d(ATIS, "adOrani") + durum.ap() * durum.d(ATIS, "apOrani");
		int iade = durum.tick(ATIS, "beklemeIadesi");
		Mermi.firlat(new Mermi(oyuncu, Hedefleme.namlu(oyuncu, 0.6), oyuncu.getLookAngle(), durum.blok(ATIS, "hiz") / 20, durum.blok(ATIS, "menzil"))
				.genislik(durum.blok(ATIS, "genislik") / 2)
				.gorsel(STIL_KS_ATIS, 1.0F)
				.isabet((h, m) -> {
					isabet(oyuncu, durum, v, h, hasar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.FIZIKSEL, ATIS);
					// LoL: Gizemli Atış isabet etkilerini uygular (Büyü Kılıcı, Sis Kenarı, Mana Akışı...)
					com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.isabetEtkileri(oyuncu, h, false);
					for (int i = 0; i < 4; i++) {
						durum.sayaclar[i] = Math.max(0, durum.sayaclar[i] - iade);
					}
					GorselEfekt.patlama(level, STIL_KS_GOC, h.getBoundingBox().getCenter(), 0.9, 6);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.8F);
		return true;
	}

	// --- 2: Büyü Akışı ------------------------------------------------------------------------------

	private boolean buyuAkisi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(AKIS, "sure");
		Mermi.firlat(new Mermi(oyuncu, Hedefleme.namlu(oyuncu, 0.6), oyuncu.getLookAngle(), durum.blok(AKIS, "hiz") / 20, durum.blok(AKIS, "menzil"))
				.genislik(durum.blok(AKIS, "genislik") / 2)
				.gorsel(STIL_KS_KURE, 0.8F)
				.isabet((h, m) -> {
					v.akisIsaretleri.put(h, sure);
					Integer eski = v.isaretGorselleri.put(h, GorselEfekt.varlik(level, STIL_KS_ISARET, h,
							Math.max(0.8, h.getBbWidth() * 1.3), sure));
					if (eski != null) GorselEfekt.bitir(level, eski, h.position());
					level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 0.8F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	// --- 3: Gizemli Göç ----------------------------------------------------------------------------------

	private boolean gizemliGoc(ServerPlayer oyuncu, PlayerState durum, Veri v, Vec3 yon) {
		ServerLevel level = oyuncu.level();
		Vec3 once = oyuncu.position();
		Vec3 sonra = Hareket.isinlanDuvarAsar(oyuncu, yon, durum.blok(GOC, "menzil")); // LoL: duvarın ardına geçer
		if (sonra == null) { // yere bağlı: ışınlanamaz, yetenek harcanmaz
			oyuncu.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("sampiyonlar.kk.yere_bagli"));
			return false;
		}
		GorselEfekt.patlama(level, STIL_KS_GOC, once.add(0, 1, 0), 1.6, 10);
		GorselEfekt.patlama(level, STIL_KS_GOC, sonra.add(0, 1, 0), 1.6, 10);
		level.playSound(null, sonra.x, sonra.y, sonra.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.3F);

		// İşaretli hedef öncelikli, yoksa en yakın düşman (hedefMenzil; 5: dikey arama, 1000: işaret önceliği — teknik)
		LivingEntity hedef = null;
		double enYakin = Double.MAX_VALUE;
		double hedefMenzil = durum.blok(GOC, "hedefMenzil");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, sonra, hedefMenzil, 5)) {
			double d = e.distanceToSqr(oyuncu) - (v.akisIsaretleri.containsKey(e) ? 1000 : 0);
			if (d < enYakin) {
				enYakin = d;
				hedef = e;
			}
		}
		if (hedef != null) {
			LivingEntity h0 = hedef;
			// Takip eden ok; +12 blok: hedef kaçarken peşinden gidebileceği pay (teknik)
			Mermi.firlat(new Mermi(oyuncu, oyuncu.getEyePosition().add(0, -0.3, 0), h0.getBoundingBox().getCenter().subtract(oyuncu.getEyePosition()),
					durum.blok(GOC, "hiz") / 20, hedefMenzil + 12)
					.takip(h0)
					.gorsel(STIL_KS_OK, 1.0F)
					.isabet((h, m) -> isabet(oyuncu, durum, v, h, durum.d(GOC, "hasar") + durum.bonusAd() * durum.d(GOC, "bonusAdOrani")
							+ durum.ap() * durum.d(GOC, "apOrani"), com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU, GOC)));
		}
		return true;
	}

	// --- 4: Gizemli Ok -----------------------------------------------------------------------------------

	private void okAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double oranlar = durum.bonusAd() * durum.d(OK, "bonusAdOrani") + durum.ap() * durum.d(OK, "apOrani");
		double sampiyonaHasar = durum.d(OK, "hasar") + oranlar;
		// LoL: minyon ve canavarlara 150/225/300 (+oranlar)
		double digerlerine = durum.d(OK, "digerHasar") + oranlar;
		// LoL'deki gibi küresel: duvarlardan geçer, harita sınırına kadar gider (rüzgar duvarı yine durdurur)
		Vec3 bas = Hedefleme.namlu(oyuncu, 0.6);
		Mermi.firlat(new Mermi(oyuncu, bas, v.okYon, durum.blok(OK, "hiz") / 20,
				Mermi.haritaMenzili(level, bas, v.okYon, durum.blok(OK, "mcMenzil")))
				.duvardanGecer()
				.dikeyPay(durum.d(OK, "mcDikeyPay"))
				.maksIsabet(Integer.MAX_VALUE)
				.genislik(durum.blok(OK, "genislik") / 2)
				.gorsel(STIL_KS_DALGA, 1.8F)
				.iz(p -> {
					if (level.getRandom().nextInt(2) == 0) level.sendParticles(ALTIN, p.x, p.y, p.z, 2, 0.6, 0.4, 0.6, 0);
				})
				.isabet((h, m) -> isabet(oyuncu, durum, v, h,
						h instanceof net.minecraft.world.entity.player.Player || h instanceof com.kuzencraft.sampiyonlar.champion.Kukla ? sampiyonaHasar : digerlerine,
						com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU, OK)));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6F, 1.6F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.6F);
	}

	// --- Pasif ve tick ---------------------------------------------------------------------------------------

	@Override
	public void vurdu(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, DamageSource kaynak, float hasar) {
		akisPatlat(oyuncu, durum, durum.veri(), hedef);
	}

	/** Yükselen Büyü Gücü: yük başına %10 bonus saldırı hızı (en çok 5). */
	private void saldiriHiziAyarla(PlayerState durum, Veri v) {
		if (durum.statlar != null) durum.statlar.kaliciAyarla("saldiriHizi", "buyu_gucu", pasif("yukBasiSaldiriHizi") * v.buyuYuk);
	}

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		ServerLevel level = oyuncu.level();
		if (v.buyuSure > 0 && --v.buyuSure == 0) {
			v.buyuYuk = 0;
			saldiriHiziAyarla(durum, v);
		}
		if (v.okSarj > 0) {
			v.okSarj--;
			if (v.okSarj == 0) okAt(oyuncu, durum, v);
		}
		Iterator<Map.Entry<LivingEntity, Integer>> it = v.akisIsaretleri.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, Integer> e = it.next();
			LivingEntity h = e.getKey();
			int kalan = e.getValue() - 1;
			if (kalan <= 0 || !h.isAlive()) {
				it.remove();
				v.isaretGorselleri.remove(h);
				continue;
			}
			e.setValue(kalan);
		}
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.buyuYuk;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk > 0 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kasif", Math.round(yuk * pasif("yukBasiSaldiriHizi") * 100)) : null;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, v.okSarj};
	}
}
