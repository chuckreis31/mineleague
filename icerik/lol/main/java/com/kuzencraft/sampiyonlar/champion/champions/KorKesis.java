package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.IkiAsamali;
import com.kuzencraft.sampiyonlar.champion.Itme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.mac.Totem;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Kör Keşiş (Kör Keşiş esinli): gözleri bağlı, enerjiyle dövüşen orman keşişi. Temel yeteneklerinin hepsi iki aşamalıdır
 * ({@link IkiAsamali}): ilk kullanımdan sonra 3 sn içinde tekrar basınca ikinci aşama çalışır.
 * <ul>
 *   <li>Pasif – Hız Akışı: her yetenekten sonra 3 sn %40 saldırı hızı; sonraki 2 vuruş enerji kazandırır (ikincisi yarısı).</li>
 *   <li>1 – Ses Dalgası / Yankılanan Darbe: ses dalgası ilk düşmana çarpar ve onu işaretler; tekrar: işaretliye atılıp
 *       eksik canına göre en çok iki katı vurur.</li>
 *   <li>2 – Koruma / Çelik İrade: dosta (şampiyon, minyon ya da kendi totemin) atılır, ikinize kalkan (kimse yoksa kendine);
 *       tekrar: 4 sn her hasardan can çalma.</li>
 *   <li>3 – Fırtına / Sakatlama: yere vurur, çevresine büyü hasarı; tekrar: vurulan düşmanları azalan yavaşlatma.</li>
 *   <li>4 – Ejder Öfkesi: düşmanı geriye tekmeler; savrulan hedefin çarptığı düşmanlar havaya kalkar ve hasar alır
 *       (tekmelenenin bonus canının %12-18'i dahil).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → kor_kesis}). Enerji: 200, 5 sn'de 50 dolar.
 */
@KayitSirasi(21)
@StilAraligi(2100)
public class KorKesis extends Champion {
	// Görsel stiller (2100-2199; çizimleri istemcide client/efekt/stil/KorKesisEfektleri)
	// Kör Keşiş (Kör Keşiş esinli; turuncu ejder ateşi, mavi ses dalgası)
	public static final int STIL_KK_DALGA = 2101;       // Ses Dalgası: mavi-beyaz hilal ses dalgası (mermi)
	public static final int STIL_KK_ISARET = 2102;      // işaretli hedef: başında dönen mavi çan halkası (varlık)
	public static final int STIL_KK_KALKAN = 2103;      // Koruma kalkanı: altın el izli halka (varlık)
	public static final int STIL_KK_FIRTINA = 2104;     // Fırtına: yere vurulan mavi şok halkası (patlama, boyut = yarıçap)
	public static final int STIL_KK_TEKME = 2105;       // Ejder Öfkesi: turuncu ejder alevi patlaması (patlama)
	public static final int STIL_KK_IZ = 2106;          // atılma izi: turuncu-mavi ışık şeridi (ışın)
	public static final int STIL_KK_YUMRUK = 2107;      // Hız Akışı yumruğu: kısa beyaz-turuncu darbe (patlama)
	public static final int STIL_KK_DEMIR = 2108;       // Çelik İrade: gövdede kızıl-turuncu aura (varlık)
	public static final int STIL_KK_SAVRULAN = 2109;    // tekmelenen hedef: arkasında ejder alevi kuyruğu (varlık)

	private static final int DALGA = 0, KORUMA = 1, FIRTINA = 2, OFKE = 3;
	private static final String AKIS = "kk_akis", DEMIR = "kk_w2";

	public KorKesis() {
		super("kor_kesis", "Kör Keşiş");
	}

	static final class Veri {
		int akis;
		long akisBitis;
		final List<LivingEntity> eVurulan = new ArrayList<>();
		int isaretGorsel;
		LivingEntity isaretli;
		final int[] pencere = new int[4];
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Yankı Avcısı", "Koruyucu Adım", "Zemin Kıran Avuç", "Fırlatan Tekme"};
	}

	@Override
	public String rol() {
		return "Orman · Dövüşçü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Dalgalanan Dinçlik",
				"Her yetenekten sonra 3 sn %40 saldırı hızı kazanırsın; sonraki 2 normal vuruşun 20-40 enerji geri verir "
						+ "(ikincisi yarısı)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Ses dalgası: ilk düşmana 60-180 (+%90 bonus SG) fiziksel, 3 sn işaretler. Tekrar bas: Yankı Atılımı — işaretliye "
						+ "atılırsın, 60-180 (+%90 bonus SG), eksik canına göre iki katına kadar. (10-6 sn, 50 + 25 enerji)",
				"Nişangahtaki dosta (şampiyon, minyon, kendi totemin) atılırsın; ikinize 60-240 (+%80 YG) kalkan (2 sn). Kimse "
						+ "yoksa kendine. Tekrar bas: Çelik Azim — 4 sn %10-26 her hasardan can çalma. (8 sn, 50 + 25 enerji)",
				"Yere vurursun: çevrene 35-135 (+%90 SG) büyü. Tekrar bas: Sakatlama — vurduğun düşmanlar 4 sn'de azalan "
						+ "%35-75 yavaşlar. (8 sn, 50 + 25 enerji)",
				"Nişangahtaki yakın düşmanı tekmelersin: 150-550 (+%200 bonus SG) fiziksel, 800 birim geriye savrulur. Çarptığı "
						+ "düşmanlar 1 sn havaya kalkar ve aynı hasarı + tekmelenenin bonus canının %12-18'ini alır. (110-60 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		boolean tekrar = aktifSureler != null && aktifSureler[slot] > 0;
		return switch (slot) {
			case DALGA -> tekrar ? Nisan.YOK : Nisan.cizgi(lolBlok(DALGA, "menzil"), lolBlok(DALGA, "genislik"));
			case KORUMA -> tekrar ? Nisan.YOK : Nisan.dost(lolBlok(KORUMA, "menzil"));
			case FIRTINA -> tekrar ? Nisan.cevre(lolBlok(FIRTINA, "yavasYaricap")) : Nisan.cevre(lolBlok(FIRTINA, "yaricap"));
			case OFKE -> Nisan.hedef(lolBlok(OFKE, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DALGA -> 10 * 20;
			case KORUMA, FIRTINA -> 8 * 20;
			case OFKE -> 110 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean tekrarKullanilabilir(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return slot < 3 && IkiAsamali.acik(oyuncu, slot);
	}

	/** LoL hareket yeteneği: köklü/yere bağlıyken kullanılamaz ({@link com.kuzencraft.sampiyonlar.champion.AtilmaEngeli}). Q'nun ikinci basışı (atılma), W'nin ilk basışı (dosta atılma). */
	@Override
	public boolean hareketYetenegi(ServerPlayer oyuncu, PlayerState durum, int slot) {
		return (slot == DALGA && IkiAsamali.acik(oyuncu, DALGA)) || (slot == KORUMA && !IkiAsamali.acik(oyuncu, KORUMA));
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		if (slot < 3 && IkiAsamali.acik(oyuncu, slot)) {
			if (!tekrarBedeli(oyuncu, durum, slot)) return false;
			boolean oldu = switch (slot) {
				case DALGA -> yankilananDarbe(oyuncu, durum, v);
				case KORUMA -> celikIrade(oyuncu, durum);
				case FIRTINA -> sakatlama(oyuncu, durum, v);
				default -> false;
			};
			if (oldu) {
				if (durum.statlar != null) durum.statlar.mana -= durum.d(slot, "tekrarMana");
				hizAkisi(oyuncu, durum, v);
			}
			return false; // ikinci aşama yeni bekleme başlatmaz
		}
		boolean oldu = switch (slot) {
			case DALGA -> sesDalgasi(oyuncu, durum, v);
			case KORUMA -> koruma(oyuncu, durum);
			case FIRTINA -> firtina(oyuncu, durum, v);
			case OFKE -> ejderOfkesi(oyuncu, durum);
			default -> false;
		};
		if (oldu) hizAkisi(oyuncu, durum, v);
		return oldu;
	}

	private static boolean tekrarBedeli(ServerPlayer oyuncu, PlayerState durum, int slot) {
		if (durum.statlar == null) return true;
		double bedel = durum.d(slot, "tekrarMana");
		if (durum.statlar.mana >= bedel) return true;
		oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.yetersiz_enerji", (int) durum.statlar.mana, (int) bedel));
		return false;
	}

	// --- Pasif: Hız Akışı ----------------------------------------------------------------------------------------------

	private void hizAkisi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		var p = durum.statlar.veri.pasif;
		int sure = (int) Math.round(p.d("sure") * 20);
		v.akis = (int) p.d("vurusSayisi");
		v.akisBitis = oyuncu.level().getGameTime() + sure;
		durum.statlar.geciciEkle("saldiriHizi", AKIS, p.d("saldiriHizi"), sure, oyuncu.level().getGameTime());
	}

	private static double akisEnerjisi(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("enerjiSeviyeleri");
		int kademe = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) kademe = i + 1;
		return p.d("enerji", kademe);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (durum.statlar == null || v.akis <= 0 || oyuncu.level().getGameTime() > v.akisBitis) return;
		Statlar st = durum.statlar;
		boolean ikinci = v.akis < st.veri.pasif.d("vurusSayisi");
		double enerji = akisEnerjisi(durum) * (ikinci ? st.veri.pasif.d("ikinciVurusCarpani") : 1);
		st.mana = Math.min(st.maxMana(), st.mana + enerji);
		if (--v.akis <= 0) st.geciciKaldir(AKIS);
		GorselEfekt.patlama(oyuncu.level(), STIL_KK_YUMRUK, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 0.9, 5);
	}

	// --- 1: Ses Dalgası / Yankılanan Darbe ---------------------------------------------------------------------------------

	private boolean sesDalgasi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Vec3 bakis = oyuncu.getLookAngle();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(bakis.scale(0.6));
		double hasar = durum.d(DALGA, "hasar") + durum.bonusAd() * durum.d(DALGA, "bonusAdOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, bakis, durum.blok(DALGA, "hiz") / 20, durum.blok(DALGA, "menzil"))
				.genislik(durum.blok(DALGA, "genislik"))
				.gorsel(STIL_KK_DALGA, 0.8F)
				.isabet((e, m) -> {
					Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.FIZIKSEL);
					int sure = durum.tick(DALGA, "isaretSure");
					IkiAsamali.ac(oyuncu, DALGA, sure, e);
					if (v.isaretGorsel > 0 && v.isaretli != null) GorselEfekt.bitir(level, v.isaretGorsel, v.isaretli.position());
					v.isaretli = e;
					v.isaretGorsel = GorselEfekt.varlik(level, STIL_KK_ISARET, e, 1, sure);
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8F, 1.6F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, 1.3F);
		return true;
	}

	private boolean yankilananDarbe(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = IkiAsamali.hedef(oyuncu, DALGA);
		if (hedef == null) return false;
		IkiAsamali.kapat(oyuncu, DALGA);
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.position();
		double hiz = durum.blok(DALGA, "atilmaHizi") / 20;
		Hareket.atil(oyuncu, hedef, hiz, 40, kim -> {
			if (!hedef.isAlive()) return;
			double eksik = 1 - hedef.getHealth() / Math.max(1, hedef.getMaxHealth());
			double h = (durum.d(DALGA, "tekrarHasar") + durum.bonusAd() * durum.d(DALGA, "tekrarBonusAdOrani"))
					* (1 + durum.d(DALGA, "eksikCanCarpani") * eksik);
			Hasar.yetenek(oyuncu, hedef, h, Hasar.Tur.FIZIKSEL);
			if (v.isaretGorsel > 0) GorselEfekt.bitir(level, v.isaretGorsel, hedef.position());
			v.isaretGorsel = 0;
			GorselEfekt.patlama(level, STIL_KK_YUMRUK, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.6, 8);
			GorselEfekt.isin(level, STIL_KK_IZ, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.8, 10);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2F, 0.8F);
		}, null);
		return true;
	}

	// --- 2: Koruma / Çelik İrade --------------------------------------------------------------------------------------------

	/** Atılınabilir dost: şampiyon, dost minyon/birim ya da kendi takımının totemi. */
	private static boolean atlanabilir(ServerPlayer oyuncu, LivingEntity e) {
		if (e == oyuncu || !e.isAlive()) return false;
		if (e instanceof Totem t) return t.takim() != null && t.takim().equals(Takimlar.takimi(oyuncu));
		if (KitleKontrol.dostMu(oyuncu, e)) return true;
		return e instanceof LolBirimi && oyuncu.getTeam() != null && oyuncu.isAlliedTo(e);
	}

	private boolean koruma(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(KORUMA, "menzil");
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, menzil + 1, e -> atlanabilir(oyuncu, e));
		ServerLevel level = oyuncu.level();
		double kalkan = durum.d(KORUMA, "kalkan") + durum.ap() * durum.d(KORUMA, "kalkanApOrani");
		int sure = durum.tick(KORUMA, "kalkanSure");
		IkiAsamali.ac(oyuncu, KORUMA, durum.tick(KORUMA, "tekrarSure"), null);
		if (hedef == null) {
			korumaVer(level, oyuncu, (float) kalkan, sure);
			return true;
		}
		Vec3 bas = oyuncu.position();
		Hareket.atil(oyuncu, hedef, durum.blok(KORUMA, "atilmaHizi") / 20, 40, kim -> {
			korumaVer(level, oyuncu, (float) kalkan, sure);
			if (!(hedef instanceof Yapi)) korumaVer(level, hedef, (float) kalkan, sure);
			GorselEfekt.isin(level, STIL_KK_IZ, bas.add(0, 1, 0), oyuncu.position().add(0, 1, 0), 0.6, 10);
		}, null);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	private static void korumaVer(ServerLevel level, LivingEntity e, float kalkan, int sure) {
		Destek.kalkan(e, kalkan, sure, "kk_w");
		GorselEfekt.varlik(level, STIL_KK_KALKAN, e, 1, sure);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
	}

	private boolean celikIrade(ServerPlayer oyuncu, PlayerState durum) {
		IkiAsamali.kapat(oyuncu, KORUMA);
		if (durum.statlar == null) return true;
		int sure = durum.tick(KORUMA, "omnivampSure");
		durum.statlar.geciciEkle("tumCanCalma", DEMIR, durum.d(KORUMA, "omnivamp"), sure, oyuncu.level().getGameTime());
		GorselEfekt.varlik(oyuncu.level(), STIL_KK_DEMIR, oyuncu, 1, sure);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.7F, 0.6F);
		return true;
	}

	// --- 3: Fırtına / Sakatlama ------------------------------------------------------------------------------------------

	private boolean firtina(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double r = durum.blok(FIRTINA, "yaricap");
		double hasar = durum.d(FIRTINA, "hasar") + durum.ad() * durum.d(FIRTINA, "adOrani");
		v.eVurulan.clear();
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, oyuncu.position(), r, 2.5)) {
			Hasar.yetenek(oyuncu, e, hasar, Hasar.Tur.BUYU);
			v.eVurulan.add(e);
		}
		if (!v.eVurulan.isEmpty()) IkiAsamali.ac(oyuncu, FIRTINA, durum.tick(FIRTINA, "tekrarSure"), null);
		GorselEfekt.patlama(level, STIL_KK_FIRTINA, oyuncu.position().add(0, 0.9, 0), r, 10);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.2F, 1.0F);
		return true;
	}

	private boolean sakatlama(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		IkiAsamali.kapat(oyuncu, FIRTINA);
		double r = durum.blok(FIRTINA, "yavasYaricap");
		for (LivingEntity e : v.eVurulan) {
			if (!e.isAlive() || e.level() != oyuncu.level() || e.distanceTo(oyuncu) > r + e.getBbWidth()) continue;
			KitleKontrol.yavaslatAzalan(e, durum.tick(FIRTINA, "yavasSure"), durum.d(FIRTINA, "yavas"));
			GorselEfekt.patlama(oyuncu.level(), STIL_KK_FIRTINA, e.position().add(0, 0.9, 0), 1.0, 8);
		}
		v.eVurulan.clear();
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
		return true;
	}

	// --- 4: Ejder Öfkesi ---------------------------------------------------------------------------------------------

	private boolean ejderOfkesi(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity hedef = Hedefleme.nisangahtaki(oyuncu, durum.blok(OFKE, "menzil") + 1.2,
				e -> KitleKontrol.dusmanMi(oyuncu, e) && !(e instanceof Yapi));
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_yakin_dusman_yok"));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double hasar = durum.d(OFKE, "hasar") + durum.bonusAd() * durum.d(OFKE, "bonusAdOrani");
		Statlar hs = Hasar.statlar(hedef);
		double bonusCan = hs != null ? hs.bonusCan() : 0;
		double carpismaHasari = hasar + bonusCan * durum.d(OFKE, "bonusCanOrani");
		Hasar.yetenek(oyuncu, hedef, hasar, Hasar.Tur.FIZIKSEL);
		Vec3 bakis = oyuncu.getLookAngle();
		double mesafe = durum.blok(OFKE, "tekmeMesafe");
		double hiz = mesafe / Math.max(1, durum.tick(OFKE, "tekmeSure"));
		int hava = durum.tick(OFKE, "havaSure");
		if (hedef.isAlive()) {
			GorselEfekt.varlik(level, STIL_KK_SAVRULAN, hedef, 1, durum.tick(OFKE, "tekmeSure") + 4);
			Itme.it(oyuncu, hedef, bakis, mesafe, hiz, durum.blok(OFKE, "carpismaYaricap"), (e, konum) -> {
				KitleKontrol.havayaKaldir(e, hava, 1.0);
				Hasar.yetenek(oyuncu, e, carpismaHasari, Hasar.Tur.FIZIKSEL);
				GorselEfekt.patlama(level, STIL_KK_TEKME, e.position().add(0, e.getBbHeight() * 0.5, 0), 1.6, 10);
				level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
			}, kim -> GorselEfekt.patlama(level, STIL_KK_TEKME, kim.position().add(0, 0.6, 0), 1.2, 8));
		}
		GorselEfekt.patlama(level, STIL_KK_TEKME, hedef.position().add(0, hedef.getBbHeight() * 0.5, 0), 2.0, 12);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.3F, 1.6F);
		return true;
	}

	// --- Tick / HUD -------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (v.akis > 0 && oyuncu.level().getGameTime() > v.akisBitis) v.akis = 0;
		for (int i = 0; i < 3; i++) v.pencere[i] = IkiAsamali.kalan(oyuncu, i);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		IkiAsamali.temizle(oyuncu);
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.akis;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return yuk > 0 ? com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.kor_kesis", yuk) : null;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return v.pencere.clone();
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	public static int akis(PlayerState durum) {
		Veri v = durum.veri();
		return v.akis;
	}
}
