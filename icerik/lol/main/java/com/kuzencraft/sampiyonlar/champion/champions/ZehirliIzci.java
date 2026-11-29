package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.GizliTuzak;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Gorunmezlik;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.Kanama;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Korluk;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.network.EfektPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Zehirli İzci (Zehirli İzci esinli): mantar şapkalı, çift tüylü küçük orman izcisi; sırtında üfleme borusu, belinde mantar torbası.
 * <ul>
 *   <li>Pasif – Gerilla Savaşı: 1,5 sn kıpırdamazsan (çalıdaysan yürürken de) görünmez olursun; görünmezlikten çıkınca
 *       5 sn saldırı hızı kazanırsın. Normal vuruş görünmezliği bozar.</li>
 *   <li>1 – Kör Eden Dart: hedefe dart; büyü hasarı ve körlük (normal vuruşları ıskalar, {@link Korluk}).</li>
 *   <li>2 – Çevik Adımlar: pasif hareket hızı (şampiyon/kule hasarı alınca 5 sn kaybolur); kullanınca 3 sn iki katı.</li>
 *   <li>3 – Zehirli Atış (pasif yuva): vuruşların ek büyü hasarı verir ve 4 sn zehirler.</li>
 *   <li>4 – Zehirli Tuzak: şarjlı görünmez mantar ({@link GizliTuzak}); basan düşmanın çevresi yavaşlar ve zehirlenir.
 *       Mantarın üstüne atılan mantar ileri seker.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → zehirli_izci}). Dart rüzgar duvarına takılır ({@link Mermi}).
 */
@KayitSirasi(30)
@StilAraligi(value = 10000, boyut = 10)
public class ZehirliIzci extends Champion {
	// Görsel stiller (10000-10009; çizimleri istemcide client/efekt/stil/ZehirliIzciEfektleri)
	public static final int STIL_ZI_DART = 10001;       // Kör Eden Dart: mor-yeşil dart (mermi)
	public static final int STIL_ZI_KOR = 10002;        // körlük: başın çevresinde dönen koyu duman (varlık)
	public static final int STIL_ZI_MANTAR = 10003;     // Zehirli Tuzak: yerde benekli mantar (varlık; tuzak varlığına bağlı)
	public static final int STIL_ZI_PATLAMA = 10004;    // mantar patlaması: yeşil zehir bulutu (patlama, boyut = yarıçap)
	public static final int STIL_ZI_ZEHIR = 10005;      // zehir: hedefin üstünde yeşil kabarcıklar (varlık)
	public static final int STIL_ZI_HIZ = 10006;        // Çevik Adımlar: ayakta yeşil hız çizgileri (varlık)
	public static final int STIL_ZI_FIRLAT = 10007;     // mantar fırlatma: dönen mantar (mermi)

	private static final int DART = 0, ADIM = 1, ZEHIR = 2, TUZAK = 3;
	static final String ZEHIR_AD = "zi_zehir", MANTAR_AD = "zi_mantar", TUZAK_TURU = "zi_mantar";

	public ZehirliIzci() {
		super("zehirli_izci", "Zehirli İzci");
		GizliTuzak.kaydet();
	}

	static final class Veri {
		Vec3 sonKonum;
		int durgun;
		boolean gizli;
		long sonSampiyonHasari = -100000;
		long wBitis;
		int wGorsel;
		int sarj = -1, sarjSayac;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Göz Yakan Dart", "Tabanları Yağla", "Zehir Uçları", "Kurbağa Mantarı Tuzağı"};
	}

	@Override
	public String rol() {
		return "Üst · Nişancı · Sinsi";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Çalılık Pususu",
				"1,5 sn kıpırdamazsan görünmez olursun (çalıdaysan yürürken de). Görünmezlikten çıkınca 5 sn %20-80 saldırı hızı "
						+ "kazanırsın. Normal vuruş görünmezliği bozar."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Nişangahtaki düşmana dart: 80-260 (+%70 YG) büyü ve 2-3 sn körlük (normal vuruşları ıskalar; minyon ve "
						+ "canavarlara 4-6 sn). (7 sn)",
				"Pasif: %12-28 hareket hızı (şampiyon ya da kule hasarı alınca 5 sn kaybolur). Kullanınca 3 sn %24-56 hareket hızı, "
						+ "hasar alsan da sürer. (14 sn)",
				"Pasif: normal vuruşların 9-65 (+%5 bonus SG, +%30 YG) ek büyü verir ve 4 sn zehirler: saniyede 6-30 (+%2,5 bonus SG, "
						+ "+%10 YG). Canavarlara %160.",
				"Nişangahtaki yere mantar atarsın (3-5 şarj, 35-25 sn'de bir dolar). 1 sn'de kurulur, sonra rakibe görünmez; 5 dk "
						+ "durur. Basan düşmanın çevresindekiler 4 sn %30-50 yavaşlar ve 200-450 (+%50 YG) büyü zehri alır. Mantarın "
						+ "üstüne atılan mantar ileri seker. (0,25 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case DART -> Nisan.hedef(lolBlok(DART, "menzil"));
			case TUZAK -> Nisan.alan(lolBlok(TUZAK, "menzil"), lolBlok(TUZAK, "yaricap"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case DART -> 7 * 20;
			case ADIM -> 14 * 20;
			case TUZAK -> 5;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case DART -> dart(oyuncu, durum);
			case ADIM -> adim(oyuncu, durum, v);
			case TUZAK -> tuzak(oyuncu, durum, v);
			default -> false;
		};
	}

	// --- Pasif: Gerilla Savaşı -----------------------------------------------------------------------------------------------

	private static double pasifSaldiriHizi(PlayerState durum) {
		var p = durum.statlar.veri.pasif;
		var esikler = p.dizi("seviyeler");
		int k = 1;
		for (int i = 0; i < esikler.size(); i++) if (durum.statlar.seviye >= esikler.get(i).getAsInt()) k = i + 1;
		return p.d("saldiriHizi", k);
	}

	/** Görünmezlikten çık (hareket ya da saldırı): sürpriz saldırı hızı. */
	private void gizlilikBitir(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (!v.gizli) return;
		v.gizli = false;
		v.durgun = 0;
		oyuncu.removeEffect(MobEffects.INVISIBILITY);
		Gorunmezlik.kaldir(oyuncu);
		AbilityManager.efektYayinla(oyuncu, new EfektPayload(EfektPayload.GIZLILIK, oyuncu.getId(), 0, 0, 0));
		if (durum.statlar != null) {
			var p = durum.statlar.veri.pasif;
			durum.statlar.geciciEkle("saldiriHizi", "zi_surpriz", pasifSaldiriHizi(durum), (int) Math.round(p.d("sure") * 20),
					oyuncu.level().getGameTime());
		}
	}

	@Override
	public boolean saldiriyaIzin(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		// Saldırı görünmezliği bozar (sürpriz saldırı hızı bu vuruştan itibaren)
		gizlilikBitir(oyuncu, durum, durum.veri());
		Veri v = durum.veri();
		v.durgun = 0;
		return true;
	}

	// --- 1: Kör Eden Dart ----------------------------------------------------------------------------------------------------

	private boolean dart(ServerPlayer oyuncu, PlayerState durum) {
		double menzil = durum.blok(DART, "menzil");
		LivingEntity hedef = Hedefleme.nisanAlinan(oyuncu, menzil + 1.2);
		if (hedef == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok",
					com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, DART)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		Vec3 yon = hedef.getBoundingBox().getCenter().subtract(bas).normalize();
		double h = durum.d(DART, "hasar") + durum.ap() * durum.d(DART, "apOrani");
		Mermi.firlat(new Mermi(oyuncu, bas, yon, durum.blok(DART, "hiz") / 20, menzil + 4)
				.takip(hedef)
				.maksIsabet(1)
				.genislik(0.4)
				.gorsel(STIL_ZI_DART, 0.5F)
				.isabet((e, m) -> {
					Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU);
					int sure = Katilim.sampiyonMu(e) ? durum.tick(DART, "korSure") : durum.tick(DART, "korSureBirim");
					Korluk.ver(e, sure);
					GorselEfekt.varlik(level, STIL_ZI_KOR, e, 1, Korluk.kalan(e));
					level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 1.5F);
				}));
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.8F, 1.9F);
		return true;
	}

	// --- 2: Çevik Adımlar ----------------------------------------------------------------------------------------------------

	private boolean adim(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(ADIM, "sure");
		v.wBitis = level.getGameTime() + sure;
		if (v.wGorsel != 0) GorselEfekt.bitir(level, v.wGorsel, oyuncu.position());
		v.wGorsel = GorselEfekt.varlik(level, STIL_ZI_HIZ, oyuncu, 1, sure);
		hizGuncelle(oyuncu, durum, v);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RABBIT_JUMP, SoundSource.PLAYERS, 1.2F, 1.4F);
		return true;
	}

	private void hizGuncelle(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (durum.statlar == null) return;
		long simdi = oyuncu.level().getGameTime();
		double hiz = 0;
		if (durum.statlar.derece[ADIM] > 0) {
			if (v.wBitis > simdi) hiz = durum.d(ADIM, "aktifHiz");
			else if (simdi - v.sonSampiyonHasari >= durum.tick(ADIM, "pasifBekleme")) hiz = durum.d(ADIM, "pasifHiz");
		}
		durum.statlar.kaliciAyarla("hareket", "zi_w", hiz);
	}

	/** Çevik Adımlar pasifi: şampiyon ya da kuleden hasar alınca 5 sn kaybolur. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(hedef instanceof ServerPlayer p) || hasar <= 0) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null) return;
		var k = kaynak.getEntity();
		if (k == p || k == null) return;
		if (k instanceof ServerPlayer || k instanceof com.kuzencraft.sampiyonlar.champion.Kukla || k instanceof com.kuzencraft.sampiyonlar.mac.Kule) {
			Veri v = d.veri();
			v.sonSampiyonHasari = p.level().getGameTime();
			hizGuncelle(p, d, v);
		}
	}

	// --- 3: Zehirli Atış -----------------------------------------------------------------------------------------------------

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		if (durum.statlar == null || hedef instanceof Yapi || durum.statlar.derece[ZEHIR] == 0 || !hedef.isAlive()) return;
		double carpan = hedef instanceof com.kuzencraft.sampiyonlar.mac.OrmanCanavari || hedef instanceof com.kuzencraft.sampiyonlar.mac.EpikCanavar
				? durum.d(ZEHIR, "canavarCarpani") : 1;
		double bonusAd = durum.bonusAd(), ap = durum.ap();
		double isabet = (durum.d(ZEHIR, "isabetHasar") + bonusAd * durum.d(ZEHIR, "isabetBonusAdOrani") + ap * durum.d(ZEHIR, "isabetApOrani")) * carpan;
		double tik = (durum.d(ZEHIR, "zehirTik") + bonusAd * durum.d(ZEHIR, "zehirBonusAdOrani") + ap * durum.d(ZEHIR, "zehirApOrani")) * carpan;
		Hasar.procHasar(oyuncu, hedef, isabet, Hasar.Tur.BUYU);
		if (hedef.isAlive()) {
			Kanama.uygula(oyuncu, hedef, ZEHIR_AD, 1, 1, durum.tick(ZEHIR, "zehirSure"), 20, tik, Hasar.Tur.BUYU, STIL_ZI_ZEHIR);
		}
	}

	// --- 4: Zehirli Tuzak ----------------------------------------------------------------------------------------------------

	private static int maksSarj(PlayerState durum) {
		return (int) Math.round(durum.d(TUZAK, "sarj"));
	}

	private boolean tuzak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj <= 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.zehirli_izci.mantar_yok", String.format("%.1f", v.sarjSayac / 20.0)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(TUZAK, "menzil");
		Vec3 yer = Hedefleme.yereNisan(oyuncu, menzil + 2);
		if (yer == null) return false;
		Vec3 fark = new Vec3(yer.x - oyuncu.getX(), 0, yer.z - oyuncu.getZ());
		if (fark.length() > menzil) {
			Vec3 k = oyuncu.position().add(fark.normalize().scale(menzil));
			Vec3 z = Hedefleme.zemin(level, new Vec3(k.x, yer.y + 1, k.z), 3, 8);
			if (z != null) yer = z;
		}
		// Mantarın üstüne atılan mantar atış yönünde ileri seker (LoL: 350/450/550 birim)
		Vec3 yon = fark.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, oyuncu.getYRot()) : fark.normalize();
		double tetik = durum.blok(TUZAK, "tetikYaricap");
		for (int i = 0; i < 4; i++) {
			GizliTuzak alttaki = null;
			for (GizliTuzak t : GizliTuzak.sahibinkiler(oyuncu.getUUID(), TUZAK_TURU)) {
				double dx = t.getX() - yer.x, dz = t.getZ() - yer.z;
				if (dx * dx + dz * dz <= tetik * tetik) {
					alttaki = t;
					break;
				}
			}
			if (alttaki == null) break;
			Vec3 ileri = yer.add(yon.scale(durum.blok(TUZAK, "sekme")));
			Vec3 z = Hedefleme.zemin(level, new Vec3(ileri.x, yer.y + 1.5, ileri.z), 3, 8);
			if (z == null) break;
			yer = z;
		}
		if (v.sarj == maksSarj(durum)) v.sarjSayac = durum.tick(TUZAK, "sarjYenileme");
		v.sarj--;
		Vec3 el = oyuncu.getEyePosition().add(0, -0.3, 0);
		GorselEfekt.mermi(level, STIL_ZI_FIRLAT, el, yer.subtract(el), 1.6, el.distanceTo(yer), 0.6, null);
		final Vec3 nokta = yer;
		GizliTuzak.koy(oyuncu, nokta, TUZAK_TURU, durum.tick(TUZAK, "kurulma"), durum.tick(TUZAK, "omur"), tetik,
				(float) durum.d(TUZAK, "can"), (float) durum.d(TUZAK, "yakinHasar"), (float) durum.d(TUZAK, "uzakHasar"),
				STIL_ZI_MANTAR, this::mantarPatladi);
		level.playSound(null, nokta.x, nokta.y, nokta.z, SoundEvents.MOSS_PLACE, SoundSource.PLAYERS, 1.2F, 1.2F);
		return true;
	}

	/** Mantar patladı: çevredeki düşmanlar yavaşlar ve zehirlenir (sahibinin şu anki YG'siyle). */
	private void mantarPatladi(GizliTuzak t, ServerPlayer sahip) {
		PlayerState d = AbilityManager.durumVarsa(sahip, this);
		if (d == null || d.statlar == null) return;
		ServerLevel level = sahip.level();
		double r = d.blok(TUZAK, "yaricap");
		GorselEfekt.patlama(level, STIL_ZI_PATLAMA, t.position(), r, 30);
		level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.6F);
		double tik = d.d(TUZAK, "zehirTik") + d.ap() * d.d(TUZAK, "zehirApOrani");
		int sure = d.tick(TUZAK, "zehirSure");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(sahip, t.position(), r, 3)) {
			KitleKontrol.yavaslat(e, d.tick(TUZAK, "yavasSure"), d.d(TUZAK, "yavas"));
			Kanama.uygula(sahip, e, MANTAR_AD, 1, 1, sure, 20, tik, Hasar.Tur.BUYU, STIL_ZI_ZEHIR);
		}
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (durum.statlar == null) return;
		ServerLevel level = oyuncu.level();
		// Mantar şarjı
		if (v.sarj < 0) v.sarj = maksSarj(durum);
		if (v.sarj < maksSarj(durum) && --v.sarjSayac <= 0) {
			v.sarj++;
			v.sarjSayac = durum.tick(TUZAK, "sarjYenileme");
		}
		hizGuncelle(oyuncu, durum, v);
		// Gerilla Savaşı: kıpırdamadan bekle (çalıda yürümek de olur)
		Vec3 k = oyuncu.position();
		boolean kipirdadi = v.sonKonum != null && k.distanceToSqr(v.sonKonum) > 1.0E-3;
		v.sonKonum = k;
		boolean cali = com.kuzencraft.sampiyonlar.mac.Sis.caliMi(oyuncu);
		if (kipirdadi && !cali) {
			gizlilikBitir(oyuncu, durum, v);
			v.durgun = 0;
		} else {
			v.durgun++;
		}
		int bekle = (int) Math.round(durum.statlar.veri.pasif.d("bekleme") * 20);
		if (v.durgun >= bekle && !com.kuzencraft.sampiyonlar.mac.Mac.oluMu(oyuncu)) {
			if (!v.gizli || level.getGameTime() % 5 == 0) Gorunmezlik.ver(oyuncu, 12);
			v.gizli = true;
		}
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		GizliTuzak.sahibininkileriKaldir(oyuncu.getUUID());
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.gizli) {
			v.gizli = false;
			oyuncu.removeEffect(MobEffects.INVISIBILITY);
			Gorunmezlik.kaldir(oyuncu);
		}
		if (durum.statlar != null) {
			durum.statlar.kaliciAyarla("hareket", "zi_w", 0);
			durum.statlar.geciciKaldir("zi_surpriz");
		}
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.zehirli_izci", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, 0, 0, Math.max(0, v.sarj) == 0 ? v.sarjSayac : 0};
	}

	// --- Testler için --------------------------------------------------------------------------------------------------------

	public static int sarj(PlayerState durum) {
		Veri v = durum.veri();
		return v.sarj < 0 ? maksSarj(durum) : v.sarj;
	}

	public static boolean gizli(PlayerState durum) {
		Veri v = durum.veri();
		return v.gizli;
	}

	public static List<GizliTuzak> mantarlar(ServerPlayer oyuncu) {
		return GizliTuzak.sahibinkiler(oyuncu.getUUID(), TUZAK_TURU);
	}
}
