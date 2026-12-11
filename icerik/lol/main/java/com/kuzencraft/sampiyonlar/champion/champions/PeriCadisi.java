package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GeciciOznitelik;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Peri Cadısı (Lulu esinli): yanındaki peri Pırıl'la dostlarını koruyan, düşmanlarını zararsız hayvancıklara çeviren cadı.
 * <ul>
 *   <li>Z – Pırıltı Mızrağı: kendisi ve Pırıl birer delici mızrak atar: 60-200 (+%50 YG) büyü, %80 yavaşlatma (2 sn'de azalır).
 *       İkinci mızrak aynı hedefe %50 vurur.</li>
 *   <li>X – Heves: düşmanı 1,2-2 sn hayvancığa çevirir (yetenek ve saldırı yok, yavaş); dosta/kendine 3-4 sn %20-30 saldırı
 *       hızı ve %25 (+%5/100 YG) hareket hızı.</li>
 *   <li>C – Yardım Et Pırıl!: dosta/kendine 70-230 (+%50 YG) kalkan (2,5 sn) ve Pırıl 6,25 sn onunla gider; düşmana aynı
 *       miktar büyü hasarı, Pırıl 4 sn onu izler (mızrak oradan çıkar).</li>
 *   <li>V – Vahşi Büyüme: dostu/kendini 7 sn büyütür: +275-575 (+%55 YG) can, %40 boyut; çevresindeki düşmanlar 1 sn havaya
 *       kalkar, sonra çevresinde %30-60 yavaşlarlar.</li>
 *   <li>Pasif – Peri Yoldaşı: Pırıl'ın taşıyıcısı her normal vuruşta 3 küçük mermi atar: her biri 5-39 (+%5 YG) büyü.</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → peri_cadisi}).
 */
@KayitSirasi(19)
@StilAraligi(1900)
public class PeriCadisi extends Champion {
	// Görsel stiller (1900-1999; çizimleri istemcide client/efekt/stil/PeriCadisiEfektleri)
	public static final int STIL_PC_PIX = 1901;         // Pırıl: omuzda süzülen mor peri (varlık; boyut 2 = düşmanı izliyor)
	public static final int STIL_PC_PIX_OK = 1902;      // Pırıl mermisi: küçük mor-pembe yıldız (mermi)
	public static final int STIL_PC_MIZRAK = 1903;      // Pırıltı Mızrağı: altın-mor yıldız mızrak + gökkuşağı iz (mermi)
	public static final int STIL_PC_DONUSUM = 1904;     // dönüşmüş hedef: pastel tüylü hayvancık (varlık)
	public static final int STIL_PC_HEVES = 1905;       // Heves (dost): ayakta pembe-sarı hız yıldızları (varlık)
	public static final int STIL_PC_KALKAN = 1906;      // Yardım Et Pırıl! kalkanı: mor-pembe baloncuk (varlık)
	public static final int STIL_PC_BUYUME = 1907;      // Vahşi Büyüme: yerde yeşil-altın sarmaşık halkası (varlık, boyut = yarıçap)
	public static final int STIL_PC_PATLAMA = 1908;     // büyüme/dönüşüm anı: mor-yeşil yıldız patlaması (patlama)
	public static final int STIL_PC_ISABET = 1909;      // mor yıldız isabeti (patlama)

	private static final int MIZRAK = 0, HEVES = 1, PIRIL = 2, BUYUME = 3;
	private static final Identifier BUYUME_BOY = Sampiyonlar.id("pc_buyume_boy");
	/** Pırıl görselinin yenilenme aralığı (sonradan bağlanan oyuncular da görsün). */
	private static final int PIX_GORSEL_SURE = 1200;

	public PeriCadisi() {
		super("peri_cadisi", "Lulu");
	}

	static final class Veri {
		// Pırıl
		LivingEntity pixTasiyici; // null = Peri Cadısı
		boolean pixDusmanda;
		int pixKalan, pixGorsel, pixYenile;
		LivingEntity pixGorselTasiyici;
		LivingEntity pixHedef;
		int pixKuyruk, pixAralik;
		// Z
		int qKalan;
		Vec3 qHedefNokta;
		// V
		LivingEntity rHedef;
		int rKalan;
		ServerLevel level;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Pırıltı Mızrağı", "Heves", "Yardım Et Pırıl!", "Vahşi Büyüme"};
	}

	@Override
	public String rol() {
		return "Destek · Büyücü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Peri Yoldaşı",
				"Perin Pırıl yanında uçar. Taşıyıcısı (sen ya da Kılavuz Peri ile dostun) her normal vuruş yaptığında Pırıl hedefe "
						+ "3 küçük mermi atar: her biri 5-39 (+%5 YG) büyü. Yoldaki ilk düşmana çarparlar."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Sen ve Pırıl nişan yönüne birer delici mızrak atarsınız: 60-200 (+%50 YG) büyü, %80 yavaşlatma (2 sn'de azalır). "
						+ "İkinci mızrak aynı hedefe %50 vurur. (7 sn)",
				"Düşman: 1,2-2 sn zararsız bir hayvancığa döner (yetenek ve saldırı yok, yavaş). Dost/kendin: 3-4 sn %20-30 saldırı "
						+ "hızı ve %25 (+%5/100 YG) hareket hızı. Kimseye bakmıyorsan kendine. (18 sn)",
				"Dost/kendin: 70-230 (+%50 YG) kalkan (2,5 sn), Pırıl 6,25 sn onunla gider. Düşman: aynı miktar büyü hasarı, Pırıl 4 sn "
						+ "onu izler (mızrağı oradan atar). (10-8 sn)",
				"Dostunu ya da kendini 7 sn büyütürsün: +275-575 (+%55 YG) can, %40 boyut; çevresindeki düşmanlar 1 sn havaya kalkar, "
						+ "sonra çevresinde %30-60 yavaşlar. (120-80 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case MIZRAK -> Nisan.cizgi(lolBlok(MIZRAK, "menzil"), lolBlok(MIZRAK, "genislik"));
			case HEVES -> Nisan.hedef(lolBlok(HEVES, "menzil"));
			case PIRIL -> Nisan.hedef(lolBlok(PIRIL, "menzil"));
			case BUYUME -> Nisan.dost(lolBlok(BUYUME, "menzil"));
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case MIZRAK -> 7 * 20;
			case HEVES -> 18 * 20;
			case PIRIL -> 8 * 20;
			case BUYUME -> 80 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		v.level = oyuncu.level();
		return switch (slot) {
			case MIZRAK -> mizrak(oyuncu, durum, v);
			case HEVES -> heves(oyuncu, durum, v);
			case PIRIL -> piril(oyuncu, durum, v);
			case BUYUME -> buyume(oyuncu, durum, v);
			default -> false;
		};
	}

	/** Nişangahtaki dost ya da düşman (kendin hariç); yoksa null. */
	private static LivingEntity nisandaki(ServerPlayer oyuncu, double menzil) {
		if (Hedefleme.kendineAtis()) return null;
		return Hedefleme.nisangahtaki(oyuncu, menzil + 1,
				e -> e != oyuncu && !(e instanceof Yapi) && (KitleKontrol.dusmanMi(oyuncu, e) || KitleKontrol.dostMu(oyuncu, e)));
	}

	// --- Pırıl ---------------------------------------------------------------------------------------------------------

	/** Pırıl'ı taşıyan (Peri Cadısı'nın kendisi, dost ya da izlediği düşman). */
	private static LivingEntity tasiyici(ServerPlayer oyuncu, Veri v) {
		return v.pixTasiyici != null && v.pixKalan > 0 && v.pixTasiyici.isAlive() && v.pixTasiyici.level() == oyuncu.level()
				? v.pixTasiyici : oyuncu;
	}

	/** Pırıl'ın dünyadaki konumu: taşıyıcının omzunun üstü; düşmandaysa onun Peri Cadısı'na göre arka tarafı. */
	private static Vec3 pixKonum(ServerPlayer oyuncu, Veri v) {
		LivingEntity t = tasiyici(oyuncu, v);
		if (t != oyuncu && v.pixDusmanda) {
			Vec3 fark = t.position().subtract(oyuncu.position());
			Vec3 duz = new Vec3(fark.x, 0, fark.z);
			duz = duz.lengthSqr() < 1.0E-4 ? Vec3.ZERO : duz.normalize();
			return t.position().add(duz.scale(t.getBbWidth() / 2 + 0.6)).add(0, t.getBbHeight() * 0.8, 0);
		}
		double a = Math.toRadians(t.yBodyRot);
		// Sağ omuz (Minecraft'ta yaw 0 = +Z yönüne bakar; sağ = -X)
		Vec3 sag = new Vec3(-Math.cos(a), 0, -Math.sin(a));
		Vec3 geri = new Vec3(Math.sin(a), 0, -Math.cos(a));
		return t.position().add(sag.scale(0.7)).add(geri.scale(0.3)).add(0, t.getBbHeight() * 0.95, 0);
	}

	private void pixTasi(ServerPlayer oyuncu, Veri v, LivingEntity yeni, int sure, boolean dusman) {
		v.pixTasiyici = yeni == oyuncu ? null : yeni;
		v.pixKalan = yeni == oyuncu ? 0 : sure;
		v.pixDusmanda = dusman;
		v.pixKuyruk = 0;
		pixGorselGuncelle(oyuncu, v, true);
	}

	private void pixGorselGuncelle(ServerPlayer oyuncu, Veri v, boolean zorla) {
		LivingEntity t = tasiyici(oyuncu, v);
		ServerLevel level = oyuncu.level();
		if (!zorla && t == v.pixGorselTasiyici && v.pixYenile-- > 0) return;
		if (v.pixGorsel > 0 && v.pixGorselTasiyici != null) GorselEfekt.bitir(level, v.pixGorsel, v.pixGorselTasiyici.position());
		// Boyut işareti: 1 = omuzda, 2 = düşmanı izliyor
		v.pixGorsel = GorselEfekt.varlik(level, STIL_PC_PIX, t, t != oyuncu && v.pixDusmanda ? 2 : 1, PIX_GORSEL_SURE + 40);
		v.pixGorselTasiyici = t;
		v.pixYenile = PIX_GORSEL_SURE;
	}

	/** Pırıl'ın 3 mermisini sıraya koyar (tick'te birer birer atılır). */
	private void pixAtes(Veri v, LivingEntity hedef, PlayerState durum) {
		if (durum.statlar == null || !hedef.isAlive() || hedef instanceof Yapi) return;
		v.pixHedef = hedef;
		v.pixKuyruk = (int) durum.statlar.veri.pasif.d("adet");
		v.pixAralik = 0;
	}

	private void pixMermi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.pixHedef;
		if (h == null || !h.isAlive() || h.level() != oyuncu.level()) {
			v.pixKuyruk = 0;
			return;
		}
		var p = durum.statlar.veri.pasif;
		double hasar = LolVeri.seviyeArasi(p.d("hasar", 1), p.d("hasar", 2), durum.statlar.seviye) + durum.ap() * p.d("apOrani");
		Vec3 bas = pixKonum(oyuncu, v);
		Vec3 son = h.getBoundingBox().getCenter();
		double hiz = LolVeri.blok(p.d("hiz")) / 20;
		Mermi.firlat(new Mermi(oyuncu, bas, son.subtract(bas), hiz, bas.distanceTo(son) + 6)
				.takip(h)
				.genislik(LolVeri.blok(p.d("genislik")))
				.gorsel(STIL_PC_PIX_OK, 0.35F)
				.isabet((e, m) -> {
					Hasar.procHasar(oyuncu, e, hasar, Hasar.Tur.BUYU);
					GorselEfekt.patlama(oyuncu.level(), STIL_PC_ISABET, m.konum(), 0.6, 5);
				}));
		oyuncu.level().playSound(null, bas.x, bas.y, bas.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4F, 1.8F);
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		if (tasiyici(oyuncu, v) == oyuncu) pixAtes(v, hedef, durum);
	}

	/** Dost taşıyıcının normal vuruşu: Pırıl ona yardım eder. */
	@Override
	public void herhangiHasar(LivingEntity hedef, DamageSource kaynak, float hasar) {
		if (!(kaynak.getEntity() instanceof LivingEntity saldiran) || saldiran == hedef) return;
		// Sadece normal vuruşlar: bizim hatta otomatik saldırı ya da vanilla yakın dövüş/ok
		boolean normal = Hasar.otomatikAktif() || !Hasar.bizim() && !AbilityManager.ekHasarAktif();
		if (!normal || Hasar.procAktif()) return;
		if (!(saldiran.level() instanceof ServerLevel level)) return;
		for (ServerPlayer p : level.players()) {
			PlayerState d = AbilityManager.durumVarsa(p, this);
			if (d == null) continue;
			Veri v = d.veri();
			if (p == saldiran || v.pixDusmanda || tasiyici(p, v) != saldiran) continue;
			if (KitleKontrol.dusmanMi(p, hedef)) pixAtes(v, hedef, d);
		}
	}

	// --- Z: Pırıltı Mızrağı -------------------------------------------------------------------------------------------

	private boolean mizrak(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.qKalan > 0) return false;
		double menzil = durum.blok(MIZRAK, "menzil");
		v.qHedefNokta = oyuncu.getEyePosition().add(oyuncu.getLookAngle().scale(menzil));
		v.qKalan = Math.max(1, durum.tick(MIZRAK, "gecikme"));
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.5F);
		return true;
	}

	private void mizrakAt(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		double menzil = durum.blok(MIZRAK, "menzil");
		double hiz = durum.blok(MIZRAK, "hiz") / 20;
		double genislik = durum.blok(MIZRAK, "genislik");
		double hasar = durum.d(MIZRAK, "hasar") + durum.ap() * durum.d(MIZRAK, "apOrani");
		Set<LivingEntity> vurulan = new HashSet<>();
		Vec3 cadi = oyuncu.getEyePosition().add(0, -0.3, 0).add(oyuncu.getLookAngle().scale(0.6));
		Vec3 pix = pixKonum(oyuncu, v);
		for (Vec3 bas : new Vec3[] {cadi, pix}) {
			Vec3 yon = v.qHedefNokta.subtract(bas);
			if (yon.lengthSqr() < 0.01) yon = oyuncu.getLookAngle();
			Mermi.firlat(new Mermi(oyuncu, bas, yon, hiz, menzil)
					.maksIsabet(99)
					.genislik(genislik)
					.gorsel(STIL_PC_MIZRAK, 0.5F)
					.isabet((e, m) -> {
						double h = vurulan.add(e) ? hasar : hasar * durum.d(MIZRAK, "ikinciCarpan");
						if (e instanceof com.kuzencraft.sampiyonlar.mac.Minyon) h *= durum.d(MIZRAK, "minyonCarpani");
						if (Hasar.yetenek(oyuncu, e, h, Hasar.Tur.BUYU) > 0 || e.isAlive()) {
							KitleKontrol.yavaslatAzalan(e, durum.tick(MIZRAK, "yavasSure"), durum.d(MIZRAK, "yavas"));
						}
						GorselEfekt.patlama(oyuncu.level(), STIL_PC_ISABET, e.position().add(0, e.getBbHeight() * 0.6, 0), 1.0, 7);
					}));
		}
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
	}

	// --- X: Heves ------------------------------------------------------------------------------------------------------

	private boolean heves(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = nisandaki(oyuncu, durum.blok(HEVES, "menzil"));
		if (hedef == null) hedef = oyuncu;
		ServerLevel level = oyuncu.level();
		if (KitleKontrol.dusmanMi(oyuncu, hedef)) {
			// LoL: düşmana giden büyü bir mermidir (2250 hız; rüzgar duvarına takılır)
			int sure = durum.tick(HEVES, "donusum");
			double hiz = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(durum.d(HEVES, "mermiHiz")) / 20;
			Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
			LivingEntity h0 = hedef;
			Mermi.firlat(new Mermi(oyuncu, bas, hedef.getBoundingBox().getCenter().subtract(bas), hiz, durum.blok(HEVES, "menzil") + 4) // +4: takipte hedef kaçarsa pay (MC)
					.takip(hedef)
					.filtre(e -> e == h0)
					.maksIsabet(1)
					.gorsel(STIL_PC_PIX_OK, 0.5F)
					.isabet((e, m) -> {
						KitleKontrol.donustur(e, sure, durum.d(HEVES, "hizAzaltma"));
						GorselEfekt.varlik(level, STIL_PC_DONUSUM, e, 1, KitleKontrol.donustuMu(e) ? sure : 1);
						GorselEfekt.patlama(level, STIL_PC_PATLAMA, e.position().add(0, 0.5, 0), 1.2, 8);
						level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.RABBIT_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.2F);
					}));
			return true;
		} else {
			int sure = durum.tick(HEVES, "sure");
			double as = durum.d(HEVES, "saldiriHizi");
			double hh = durum.d(HEVES, "hareket") + durum.ap() * durum.d(HEVES, "hareketApOrani");
			var st = Hasar.statlar(hedef);
			if (st != null) {
				st.geciciEkle("saldiriHizi", "pc_w_as", as, sure, level.getGameTime());
				st.geciciEkle("hareket", "pc_w_hh", hh, sure, level.getGameTime());
			} else {
				hedef.addEffect(new MobEffectInstance(MobEffects.SPEED, sure, 1)); // LoL statı olmayan varlık: vanilla hız (MC uyarlaması)
			}
			GorselEfekt.varlik(level, STIL_PC_HEVES, hedef, 1, sure);
			level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.6F);
		}
		if (hedef != oyuncu) {
			Vec3 bas = oyuncu.getEyePosition().add(0, -0.3, 0);
			Vec3 son = hedef.getBoundingBox().getCenter();
			GorselEfekt.mermi(level, STIL_PC_PIX_OK, bas, son.subtract(bas), 1.6, bas.distanceTo(son), 0.5, hedef);
		}
		return true;
	}

	// --- C: Yardım Et Pırıl! ---------------------------------------------------------------------------------------------

	private boolean piril(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = nisandaki(oyuncu, durum.blok(PIRIL, "menzil"));
		if (hedef == null) hedef = oyuncu;
		ServerLevel level = oyuncu.level();
		double miktar = durum.d(PIRIL, "hasar") + durum.ap() * durum.d(PIRIL, "apOrani");
		Vec3 eski = pixKonum(oyuncu, v);
		if (KitleKontrol.dusmanMi(oyuncu, hedef)) {
			Hasar.yetenek(oyuncu, hedef, miktar, Hasar.Tur.BUYU);
			pixTasi(oyuncu, v, hedef, durum.tick(PIRIL, "dusmanSure"), true);
			GorselEfekt.patlama(level, STIL_PC_ISABET, hedef.position().add(0, hedef.getBbHeight() * 0.6, 0), 1.4, 8);
		} else {
			Destek.kalkan(hedef, (float) miktar, durum.tick(PIRIL, "kalkanSure"), "pc_e");
			GorselEfekt.varlik(level, STIL_PC_KALKAN, hedef, 1, durum.tick(PIRIL, "kalkanSure"));
			pixTasi(oyuncu, v, hedef, durum.tick(PIRIL, "pixSure"), false);
		}
		// Pırıl uçarak yeni yerine gider
		Vec3 son = hedef.getBoundingBox().getCenter();
		if (eski.distanceTo(son) > 0.8) {
			GorselEfekt.mermi(level, STIL_PC_PIX_OK, eski, son.subtract(eski), 1.6, eski.distanceTo(son), 0.8, hedef);
		}
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8F, 1.6F);
		return true;
	}

	// --- V: Vahşi Büyüme ------------------------------------------------------------------------------------------------

	private boolean buyume(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity hedef = Hedefleme.nisanAlinanDost(oyuncu, durum.blok(BUYUME, "menzil") + 1);
		if (hedef == null) hedef = oyuncu;
		ServerLevel level = oyuncu.level();
		int sure = durum.tick(BUYUME, "sure");
		double can = durum.d(BUYUME, "can") + durum.ap() * durum.d(BUYUME, "apOrani");
		Destek.azamiCanEkle(hedef, can, sure, "pc_r");
		GeciciOznitelik.ekle(hedef, Attributes.SCALE, BUYUME_BOY, durum.d(BUYUME, "boyut"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, sure);
		double r = durum.blok(BUYUME, "yaricap");
		int hava = durum.tick(BUYUME, "havaSure");
		double itmeHizi = durum.blok(BUYUME, "itme") / Math.max(1, hava) * 1.6; // ×1,6: MC sürtünmesi telafisi (~275 birim)
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, hedef.position(), r, 3)) {
			KitleKontrol.havayaKaldir(e, hava, 1.0);
			Vec3 fark = new Vec3(e.getX() - hedef.getX(), 0, e.getZ() - hedef.getZ());
			Vec3 yon = fark.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : fark.normalize();
			Hareket.zorlaHiz(e, new Vec3(yon.x * itmeHizi, e.getDeltaMovement().y, yon.z * itmeHizi));
		}
		v.rHedef = hedef;
		v.rKalan = sure;
		GorselEfekt.varlik(level, STIL_PC_BUYUME, hedef, r, sure);
		GorselEfekt.patlama(level, STIL_PC_PATLAMA, hedef.position().add(0, 1, 0), r, 12);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.6F);
		level.playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 0.7F);
		return true;
	}

	private void buyumeTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		LivingEntity h = v.rHedef;
		if (h == null || !h.isAlive() || --v.rKalan <= 0) {
			v.rHedef = null;
			v.rKalan = 0;
			return;
		}
		// Alandaki yavaşlatma 5 tick'te bir tazelenir (sunucu yükü); kalış = tazeleme aralığı + LoL'deki 0,25 sn
		if (v.rKalan % 5 != 0) return;
		int kalis = 5 + durum.tick(BUYUME, "yavasKalis");
		for (LivingEntity e : KitleKontrol.alandakiDusmanlar(oyuncu, h.position(), durum.blok(BUYUME, "yaricap"), 3)) {
			KitleKontrol.yavaslat(e, kalis, durum.d(BUYUME, "yavas"));
		}
	}

	// --- Tick ------------------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		v.level = oyuncu.level();
		if (v.pixKalan > 0 && (--v.pixKalan == 0 || v.pixTasiyici == null || !v.pixTasiyici.isAlive())) {
			v.pixTasiyici = null;
			v.pixKalan = 0;
			v.pixDusmanda = false;
		}
		pixGorselGuncelle(oyuncu, v, false);
		if (v.pixKuyruk > 0 && durum.statlar != null && v.pixAralik-- <= 0) {
			pixMermi(oyuncu, durum, v);
			v.pixKuyruk--;
			// Mermiler arası süre (pasif "aralik", sn); sayaç 0'a inince bir sonraki tick'te atar
			v.pixAralik = (int) Math.round(durum.statlar.veri.pasif.d("aralik") * 20) - 1;
		}
		if (v.qKalan > 0 && --v.qKalan == 0) mizrakAt(oyuncu, durum, v);
		if (v.rHedef != null) buyumeTick(oyuncu, durum, v);
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		PlayerState durum = AbilityManager.durum(oyuncu);
		if (durum == null || !(durum.veri instanceof Veri v)) return;
		if (v.pixGorsel > 0 && v.pixGorselTasiyici != null) GorselEfekt.bitir(oyuncu.level(), v.pixGorsel, v.pixGorselTasiyici.position());
		v.pixGorsel = 0;
		v.pixGorselTasiyici = null;
	}

	/** Ölünce süren yetenek durumu biter (dirilince kaldığı yerden sürmesin). */
	@Override
	public void olunce(ServerPlayer oyuncu, PlayerState durum) {
		if (!(durum.veri instanceof Veri v)) return;
		// Pırıl sahibine döner (ölüyken dostun vuruşu mermi sırası biriktirmesin); görselini dirilince tick yeniden kurar
		v.pixTasiyici = null;
		v.pixKalan = 0;
		v.pixDusmanda = false;
		v.pixHedef = null;
		v.pixKuyruk = 0;
		if (v.pixGorsel > 0 && v.pixGorselTasiyici != null) GorselEfekt.bitir(oyuncu.level(), v.pixGorsel, v.pixGorselTasiyici.position());
		v.pixGorsel = 0;
		v.pixGorselTasiyici = null;
		// Bekleyen mızrak atılmaz; Vahşi Büyüme'nin yavaşlatma alanı biter (hedefin canı ve boyu kendi süresiyle kalır)
		v.qKalan = 0;
		v.rHedef = null;
		v.rKalan = 0;
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {v.qKalan, 0, v.pixKalan, v.rKalan};
	}

	// --- Testler için ----------------------------------------------------------------------------------------------------

	/** Pırıl'ı taşıyan (Peri Cadısı'nın kendisi dahil). */
	public static LivingEntity pirilTasiyicisi(ServerPlayer oyuncu, PlayerState durum) {
		return tasiyici(oyuncu, durum.veri());
	}

	/** Pırıl'ın sırada bekleyen mermi sayısı. */
	public static int pirilKuyrugu(PlayerState durum) {
		Veri v = durum.veri();
		return v.pixKuyruk;
	}
}
