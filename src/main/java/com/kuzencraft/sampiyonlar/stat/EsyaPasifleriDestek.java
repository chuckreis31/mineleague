package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.Pasif;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Destek son yükseltme eşyaları (B1: Kan Şarkısı, Semavi Direniş, Hayalperest, Gündönümü Kızağı, Zaz'Zak'ın Taşkını)
 * ve 3. kademe çizme pasifleri (B2: Kızıl Ionia Çizmeleri, Tezyürüyüş Çizmeleri, Ebedi Yol, Zırhlı Atılım, Zincirli Eziciler).
 */
public final class EsyaPasifleriDestek {
	private EsyaPasifleriDestek() {}

	public static final class Durum {
		public long kanSarkisiBitis = -1, kanSarkisiHazir;
		public long kutsamaKirilma = -1, kutsamaHazir;
		public boolean kutsamaAktif;
		public long hayalHazir;
		public long kizakHazir;
		public long zazzakHazir;
		public long noxusKalkanHazir;
		public long acelecilikSonTick = -1;
	}

	private record Baloncuk(UUID veren, long bitis, double maviMiktar, double morHasar, boolean maviVar, boolean morVar) {}
	private record AzalanHiz(long baslangic, long bitis, double ilkHiz) {}
	private record ZazzakPatlama(UUID kaynak, ServerLevel level, Vec3 konum, long zaman, double hasar, double yaricap) {}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	/** Kan Şarkısı zayıflığı: hedef kimliği → {bitiş, artış oranı}. */
	private static final Map<Integer, double[]> ZAYIFLIK = new HashMap<>();
	/** Hayalperest baloncukları: dost oyuncu/varlık kimliği → baloncuk. */
	private static final Map<Integer, Baloncuk> BALONCUKLAR = new HashMap<>();
	/** Gündönümü Kızağı azalan hareket hızı: oyuncu → kayıt. */
	private static final Map<UUID, AzalanHiz> AZALAN_HIZLAR = new HashMap<>();
	private static final List<ZazzakPatlama> PATLAMALAR = new ArrayList<>();
	/** Toz renkleri (görsel): Hayalperest baloncukları, Dağın Kutsaması şok dalgası. */
	private static final int MAVI_BALONCUK = 0x70C0FF, MOR_BALONCUK = 0xC070FF, KUTSAMA_TOZU = 0x70D8FF;

	public static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
		ZAYIFLIK.clear();
		BALONCUKLAR.clear();
		AZALAN_HIZLAR.clear();
		PATLAMALAR.clear();
	}

	public static void oyuncuTemizle(UUID oyuncu) {
		PATLAMALAR.removeIf(p -> p.kaynak.equals(oyuncu));
		AZALAN_HIZLAR.remove(oyuncu);
	}

	public static void statlariTemizle(Statlar st) {
		st.kaliciAyarla("ad", "noxusSevki", 0);
		st.kaliciAyarla("ap", "noxusSevki", 0);
		st.kaliciAyarla("iyilesmeGucu", "ebediYol", 0);
		st.kaliciAyarla("canYenilemeDuz", "ebediYol", 0);
		st.geciciKaldir("noxus_acelecilik");
		st.geciciKaldir("kizak_hizi");
	}

	// --- Durum güncelleme ve statlar ----------------------------------------------------------------------

	public static void guncelle(ServerPlayer p, Statlar st) {
		if (st == null) return;
		statGuncelle(p, st);
	}

	public static void statGuncelle(ServerPlayer p, Statlar st) {
		if (st == null) return;
		Pasif sevk = EsyaPasifleri.pasif(p, "noxusSevki");
		st.kaliciAyarla("ad", "noxusSevki", 0);
		st.kaliciAyarla("ap", "noxusSevki", 0);
		if (sevk != null) {
			double guc = sevk.d("oran") * st.hareketHizi();
			boolean sg = st.bonusAd() > st.ap() || Math.abs(st.bonusAd() - st.ap()) < 1e-6 && !buyucuMu(p);
			if (sg) {
				double oran = LolVeri.runler().get("uyarlanirSg").getAsDouble();
				st.kaliciAyarla("ad", "noxusSevki", guc * oran);
			} else {
				st.kaliciAyarla("ap", "noxusSevki", guc);
			}
		}

		Pasif ebedi = EsyaPasifleri.pasif(p, "simdiVeSonsuzaDek");
		st.kaliciAyarla("iyilesmeGucu", "ebediYol", 0);
		st.kaliciAyarla("canYenilemeDuz", "ebediYol", 0);
		if (ebedi != null && p.getHealth() <= p.getMaxHealth() * ebedi.d("esik")) {
			double artis = ebedi.d("destekArtisi");
			st.kaliciAyarla("iyilesmeGucu", "ebediYol", artis);
			st.kaliciAyarla("canYenilemeDuz", "ebediYol", st.canYenileme() * artis);
		}
	}

	private static boolean buyucuMu(ServerPlayer p) {
		Champion c = ChampionRegistry.get(p.getAttached(com.kuzencraft.sampiyonlar.Sampiyonlar.SECILI_SAMPIYON));
		if (c == null) return false;
		String r = c.rol();
		return r.startsWith("Büyücü") || r.startsWith("Destek");
	}

	private static int seviye(LivingEntity e) {
		Statlar st = Hasar.statlar(e);
		return st == null ? 1 : st.seviye;
	}

	// --- Hasar çıkışı / girişi çarpanları -----------------------------------------------------------------

	/** Verilen hasar çarpanı (Kan Şarkısı zayıflığı + Ebedi Yol %4 hasar). */
	public static double cikisCarpani(ServerPlayer kaynak, LivingEntity hedef) {
		double c = gelenCarpan(hedef);
		Pasif ebedi = EsyaPasifleri.pasif(kaynak, "simdiVeSonsuzaDek");
		if (ebedi != null && kaynak.getHealth() > kaynak.getMaxHealth() * ebedi.d("esik")) {
			c *= 1 + ebedi.d("hasarArtisi");
		}
		return c;
	}

	/** Her kaynaktan hedefe gelen hasar çarpanı (Kan Şarkısı Zayıflığı Açığa Çıkar). */
	public static double gelenCarpan(LivingEntity hedef) {
		double[] z = ZAYIFLIK.get(hedef.getId());
		if (z == null) return 1;
		if (hedef.level().getGameTime() >= z[0]) {
			ZAYIFLIK.remove(hedef.getId());
			return 1;
		}
		return 1 + z[1];
	}

	/** Hedef Kan Şarkısı zayıflığı altında mı? (testler için) */
	public static boolean zayiflikAcikMi(LivingEntity e) {
		return gelenCarpan(e) > 1;
	}

	/** Dağın Kutsaması (Semavi Direniş) ve Hayalperest Mavi Baloncuk hasar azaltması. */
	public static float gelenHasarAzalt(LivingEntity kaynak, LivingEntity hedef, float son) {
		if (son <= 0 || !(hedef instanceof ServerPlayer p)) return son;
		long simdi = p.level().getGameTime();
		// Dağın Kutsaması (şampiyondan gelen hasar)
		Pasif kut = EsyaPasifleri.pasif(p, "daginKutsamasi");
		if (kut != null && kaynak != null && kaynak != p && EsyaPasifleri.sampiyon(kaynak)) {
			Durum d = durum(p);
			if (!d.kutsamaAktif && simdi >= d.kutsamaHazir) {
				d.kutsamaAktif = true;
				d.kutsamaKirilma = simdi + kut.tick("kalanSure");
			}
			if (d.kutsamaAktif && simdi < d.kutsamaKirilma) {
				Statlar st = Hasar.statlar(p);
				double az = st != null && !st.yakin() ? kut.d("azaltmaUzak") : kut.d("azaltmaYakin");
				son *= (float) (1 - az);
			}
		}
		// Hayalperest Mavi Baloncuk
		Baloncuk b = BALONCUKLAR.get(hedef.getId());
		if (b != null && simdi < b.bitis && b.maviVar && kaynak != null && kaynak != p && EsyaPasifleri.sampiyon(kaynak)) {
			float az = Hasar.olcekle(hedef, b.maviMiktar);
			son = Math.max(0, son - az);
			BALONCUKLAR.put(hedef.getId(), new Baloncuk(b.veren, b.bitis, b.maviMiktar, b.morHasar, false, b.morVar));
		}
		return son;
	}

	/** Zırhlı Atılım / Zincirli Eziciler: şampiyondan ilgili türde hasar gelince kalkan. */
	public static void kalkanTetikle(LivingEntity kaynak, LivingEntity hedef, Hasar.Tur tur) {
		if (!(hedef instanceof ServerPlayer p) || kaynak == null || kaynak == p || !EsyaPasifleri.sampiyon(kaynak)) return;
		Pasif x = EsyaPasifleri.pasif(p, "noxusKalkani");
		if (x == null || !x.v().get("hasarTuru").getAsString().equals(tur.name())) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi < d.noxusKalkanHazir) return;
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		double taban = LolVeri.seviyeArasi(x.d("kalkanSv1"), x.d("kalkanSv18"), st.seviye);
		double miktar = taban + x.d("bonusCanOrani") * st.bonusCan();
		Destek.kalkan(p, (float) miktar, x.tick("sure"), "noxus_kalkani");
		d.noxusKalkanHazir = simdi + x.tick("bekleme");
	}

	// --- Yetenek / Sihirdar / İsabet / Hasar olayları -------------------------------------------------------

	public static void yetenekKullanildi(ServerPlayer p) {
		Pasif kan = EsyaPasifleri.pasif(p, "kanSarkisi");
		if (kan == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi >= d.kanSarkisiHazir) {
			d.kanSarkisiBitis = simdi + kan.tick("sure");
		}
	}

	public static void sihirdarBuyusuKullanildi(ServerPlayer p) {
		acelecilikVer(p);
	}

	private static void acelecilikVer(ServerPlayer p) {
		Pasif x = EsyaPasifleri.pasif(p, "noxusAceleciligi");
		Statlar st = Hasar.statlar(p);
		if (x == null || st == null) return;
		long simdi = p.level().getGameTime();
		Durum d = durum(p);
		if (d.acelecilikSonTick == simdi) return;
		d.acelecilikSonTick = simdi;
		double oran = st.yakin() ? x.d("yakin") : x.d("uzak");
		st.geciciEkle("hareket", "noxus_acelecilik", oran, x.tick("sure"), simdi);
	}

	/** Normal vuruş isabeti: Kan Şarkısı Büyü Kılıcı + Zayıflığı Açığa Çıkar. */
	public static void isabet(ServerPlayer p, LivingEntity hedef, boolean vurus, boolean buyuKiliciTetikler) {
		if (!buyuKiliciTetikler || hedef.level().isClientSide() || !hedef.isAlive()) return;
		Pasif kan = EsyaPasifleri.pasif(p, "kanSarkisi");
		if (kan == null) return;
		Durum d = durum(p);
		long simdi = p.level().getGameTime();
		if (simdi > d.kanSarkisiBitis) return;
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		d.kanSarkisiBitis = -1;
		d.kanSarkisiHazir = simdi + kan.tick("bekleme");
		double hasar = kan.d("temelAdOrani") * st.temelAd();
		Hasar.proc(() -> Hasar.procHasar(p, hedef, hasar, Hasar.Tur.FIZIKSEL));
		if (EsyaPasifleri.sampiyon(hedef)) {
			double oran = st.yakin() ? kan.d("zayiflikYakin") : kan.d("zayiflikUzak");
			ZAYIFLIK.put(hedef.getId(), new double[] {simdi + kan.tick("zayiflikSure"), oran});
		}
		p.level().sendParticles(ParticleTypes.ENCHANTED_HIT, hedef.getX(), hedef.getY(0.6), hedef.getZ(), 12, 0.3, 0.4, 0.3, 0.15);
	}

	/** Şampiyona hasar verildi: Zaz'Zak'ın Taşkını, Hayalperest Mor Baloncuk, Kızıl Ionia Çizmeleri. */
	public static void hasarVerildi(ServerPlayer kaynak, LivingEntity hedef, float kayip, boolean otomatik, boolean proc) {
		if (kayip <= 0 || hedef == kaynak || !KitleKontrol.dusmanMi(kaynak, hedef)) return;
		long simdi = kaynak.level().getGameTime();
		boolean samp = EsyaPasifleri.sampiyon(hedef);
		// Hayalperest Mor Baloncuk (sahibin şampiyona sonraki vuruş/yetenek hasarına ek büyü hasarı)
		if (samp && !proc) {
			Baloncuk b = BALONCUKLAR.get(kaynak.getId());
			if (b != null && simdi < b.bitis && b.morVar) {
				BALONCUKLAR.put(kaynak.getId(), new Baloncuk(b.veren, b.bitis, b.maviMiktar, b.morHasar, b.maviVar, false));
				Hasar.proc(() -> Hasar.procHasar(kaynak, hedef, b.morHasar, Hasar.Tur.BUYU));
			}
		}
		if (!otomatik && !proc && samp) {
			acelecilikVer(kaynak);
			Pasif zaz = EsyaPasifleri.pasif(kaynak, "zazzakPatlamasi");
			if (zaz != null) {
				Durum d = durum(kaynak);
				if (simdi >= d.zazzakHazir) {
					d.zazzakHazir = simdi + zaz.tick("bekleme");
					Statlar st = Hasar.statlar(kaynak);
					double ap = st == null ? 0 : st.ap();
					double h = zaz.d("sabit") + zaz.d("apOrani") * ap + zaz.d("maxCanOrani") * Hasar.lolCan(hedef, hedef.getMaxHealth());
					PATLAMALAR.add(new ZazzakPatlama(kaynak.getUUID(), kaynak.level(), hedef.position(),
							simdi + zaz.tick("gecikme"), h, LolVeri.blok(zaz.d("yaricap"))));
				}
			}
		}
	}

	/** Dosta iyileştirme veya kalkan verildi: Hayalperest baloncukları + Kızıl Ionia Çizmeleri. */
	public static void destekVerildi(ServerPlayer verici, LivingEntity alan) {
		if (verici == null || alan == null || alan == verici || KitleKontrol.dusmanMi(verici, alan)) return;
		if (!EsyaPasifleri.sampiyon(alan)) return;
		acelecilikVer(verici);
		Pasif x = EsyaPasifleri.pasif(verici, "hayalperest");
		if (x == null) return;
		Durum d = durum(verici);
		long simdi = verici.level().getGameTime();
		if (simdi < d.hayalHazir) return;
		d.hayalHazir = simdi + x.tick("bekleme");
		int sv = seviye(alan);
		double mavi = LolVeri.seviyeArasi(x.d("maviSv1"), x.d("maviSv18"), sv);
		double mor = LolVeri.seviyeArasi(x.d("morSv1"), x.d("morSv18"), sv);
		BALONCUKLAR.put(alan.getId(), new Baloncuk(verici.getUUID(), simdi + x.tick("sure"), mavi, mor, true, true));
		if (alan.level() instanceof ServerLevel lv) {
			// Toz Takimlar.tozGoreli'den (tick sonunda oyuncu başına tek paket, 32 blok + sis süzmesi); renk iki tarafta aynı
			String takim = Takimlar.takimi(verici);
			Takimlar.tozGoreli(lv, takim, MAVI_BALONCUK, MAVI_BALONCUK, 1.0F, alan.getX(), alan.getY(0.8), alan.getZ(), 8, 0.35, 0.35, 0.35);
			Takimlar.tozGoreli(lv, takim, MOR_BALONCUK, MOR_BALONCUK, 1.0F, alan.getX(), alan.getY(0.8), alan.getZ(), 8, 0.35, 0.35, 0.35);
		}
	}

	/** Rakip şampiyona yavaşlatma veya hareketsizleştirme uygulandı: Gündönümü Kızağı. */
	public static void kitleKontrol(LivingEntity hedef, ServerPlayer kaynak) {
		if (kaynak == null || hedef == kaynak || !EsyaPasifleri.sampiyon(hedef) || !KitleKontrol.dusmanMi(kaynak, hedef)) return;
		Pasif x = EsyaPasifleri.pasif(kaynak, "gundonumuKizagi");
		if (x == null) return;
		Durum d = durum(kaynak);
		long simdi = kaynak.level().getGameTime();
		if (simdi < d.kizakHazir) return;
		d.kizakHazir = simdi + x.tick("bekleme");
		double iyilesme = LolVeri.seviyeArasi(x.d("iyilesmeSv1"), x.d("iyilesmeSv18"), seviye(kaynak));
		int hizSure = x.tick("sure");
		double hiz = x.d("hiz");
		Destek.iyilestir(kaynak, (float) iyilesme);
		AZALAN_HIZLAR.put(kaynak.getUUID(), new AzalanHiz(simdi, simdi + hizSure, hiz));
		Statlar st = Hasar.statlar(kaynak);
		if (st != null) st.geciciEkle("hareket", "kizak_hizi", hiz, 6, simdi);
		// Yakındaki en yaralı dost şampiyon
		double r = LolVeri.blok(x.d("yaricap"));
		ServerPlayer enYarali = null;
		double enOran = Double.MAX_VALUE;
		String takim = Takimlar.takimi(kaynak);
		if (takim != null) {
			for (ServerPlayer dost : Mac.yasayanDostlar(kaynak.level().getServer(), takim)) {
				if (dost == kaynak || dost.distanceToSqr(kaynak) > r * r) continue;
				double oran = dost.getHealth() / Math.max(1, dost.getMaxHealth());
				if (oran < enOran) {
					enOran = oran;
					enYarali = dost;
				}
			}
		}
		if (enYarali != null) {
			Destek.iyilestir(enYarali, (float) iyilesme);
			AZALAN_HIZLAR.put(enYarali.getUUID(), new AzalanHiz(simdi, simdi + hizSure, hiz));
			Statlar dst = Hasar.statlar(enYarali);
			if (dst != null) dst.geciciEkle("hareket", "kizak_hizi", hiz, 6, simdi);
		}
		kaynak.level().playSound(null, kaynak.getX(), kaynak.getY(), kaynak.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	/** Hayalperest baloncuk durumu (testler). */
	public static boolean hayalperestAktifMi(LivingEntity e) {
		Baloncuk b = BALONCUKLAR.get(e.getId());
		return b != null && e.level().getGameTime() < b.bitis && (b.maviVar || b.morVar);
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	public static void tick(MinecraftServer server) {
		// Semavi Direniş (Dağın Kutsaması) kırılma şok dalgası
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Durum d = DURUMLAR.get(p.getUUID());
			if (d == null || !d.kutsamaAktif) continue;
			long simdi = p.level().getGameTime();
			if (simdi < d.kutsamaKirilma) continue;
			d.kutsamaAktif = false;
			Pasif kut = EsyaPasifleri.pasif(p, "daginKutsamasi");
			if (kut != null) {
				d.kutsamaHazir = simdi + kut.tick("bekleme");
				double r = LolVeri.blok(kut.d("yaricap"));
				int sure = kut.tick("yavaslatmaSure");
				double yav = kut.d("yavaslatma");
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, p.position(), r, 3)) {
					KitleKontrol.yavaslat(e, sure, yav);
				}
				Takimlar.tozGoreli(p.level(), Takimlar.takimi(p), KUTSAMA_TOZU, KUTSAMA_TOZU, 1.3F, p.getX(), p.getY(0.5), p.getZ(), 16, r * 0.4, 0.3, r * 0.4);
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
			}
		}
		// Gündönümü Kızağı azalan hareket hızı
		for (Iterator<Map.Entry<UUID, AzalanHiz>> it = AZALAN_HIZLAR.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, AzalanHiz> en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			if (p == null) {
				it.remove();
				continue;
			}
			long simdi = p.level().getGameTime();
			AzalanHiz h = en.getValue();
			if (simdi >= h.bitis) {
				it.remove();
				continue;
			}
			if (simdi % 5 == 0) {
				double oran = 1.0 - (simdi - h.baslangic) / (double) Math.max(1, h.bitis - h.baslangic);
				Statlar st = Hasar.statlar(p);
				if (st != null) st.geciciEkle("hareket", "kizak_hizi", h.ilkHiz * Math.max(0, oran), 6, simdi);
			}
		}
		// Zaz'Zak'ın Taşkını gecikmeli patlamalar
		for (Iterator<ZazzakPatlama> it = PATLAMALAR.iterator(); it.hasNext();) {
			ZazzakPatlama zp = it.next();
			long simdi = zp.level.getGameTime();
			if (simdi < zp.zaman) continue;
			it.remove();
			ServerPlayer p = server.getPlayerList().getPlayer(zp.kaynak);
			if (p == null) continue;
			Hasar.proc(() -> {
				for (LivingEntity e : KitleKontrol.alandakiDusmanlar(p, zp.konum, zp.yaricap, 4)) {
					Hasar.procHasar(p, e, zp.hasar, Hasar.Tur.BUYU);
				}
			});
			zp.level.sendParticles(ParticleTypes.WITCH, zp.konum.x, zp.konum.y + 0.5, zp.konum.z, 20, zp.yaricap * 0.4, 0.4, zp.yaricap * 0.4, 0.05);
			zp.level.playSound(null, zp.konum.x, zp.konum.y, zp.konum.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
		}
	}

	static { MacDurumu.kaydet("EsyaPasifleriDestek", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
