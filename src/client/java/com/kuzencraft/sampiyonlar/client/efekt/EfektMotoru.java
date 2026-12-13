package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.champion.GorselEfekt.*;

import com.kuzencraft.sampiyonlar.network.GorselPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * İstemci efekt motoru: sunucudan gelen {@link GorselPayload}'ları canlı efektlere çevirir, her tick ilerletir,
 * her kare {@link Ciz} yapı taşlarıyla dünyaya çizer. Varlık oluşturmaz; sunucuya yük bindirmez.
 */
public final class EfektMotoru {
	private static final List<Efekt> AKTIF = new ArrayList<>();
	private static final Map<Integer, Efekt> KIMLIKLI = new HashMap<>();
	private static final Ciz CIZ = new Ciz();

	private EfektMotoru() {}

	/** Bağlantı kesilince / yeni dünyada (IstemciDurumu). */
	public static void temizle() {
		AKTIF.clear();
		KIMLIKLI.clear();
	}

	public static void init() {
		Stiller.init();
		Gorunum.init(); // Ar-Ge 23: birimlerin görünen durumu (halkalar, KK çubuğu, can çubuğu ekleri, sabır)
		SonVurusGostergesi.init(); // son vuruş göstergesi (düz vuruş hasarım, sunucudan)
		GorulduSimgesi.kaydet(); // Ar-Ge 23 A11
		SavasYazilari.init(); // Ar-Ge 23 A4: uçan savaş sayıları
		ClientPlayNetworking.registerGlobalReceiver(GorselPayload.TYPE, (p, ctx) -> ekle(p));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.isPaused()) return;
			Iterator<Efekt> it = AKTIF.iterator();
			while (it.hasNext()) {
				Efekt e = it.next();
				e.tick();
				if (!e.canli()) {
					it.remove();
					if (e.id > 0) KIMLIKLI.remove(e.id);
				}
			}
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(ctx -> {
			boolean mac = com.kuzencraft.sampiyonlar.client.Gorus.macEkrani();
			if (AKTIF.isEmpty() && Gosterge.aktif == null && !mac && Gorunum.bos()) return;
			Minecraft mc = Minecraft.getInstance();
			var kam = ctx.levelState().cameraRenderState;
			CIZ.toplayici = ctx.submitNodeCollector();
			CIZ.poz = ctx.poseStack();
			CIZ.kamera = kam.pos;
			CIZ.kameraYon = kam.orientation;
			CIZ.kesir = KatmanAnahtari.kesirDondur ? 1F : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
			CIZ.zaman = (mc.level == null ? 0 : mc.level.getGameTime() % 100000) + CIZ.kesir;
			KatmanAnahtari.kareBasi(); // testler: katman anahtarları ve sayaçlar (varsayılan hepsi açık)
			CIZ.kareBasla(); // Ar-Ge 27: katkılı ışık toplamı (beyaz perde tavanı) bu karenin efektleriyle hesaplanır
			karolariBul();
			for (Efekt e : AKTIF) {
				if (!KatmanAnahtari.cizilir(e)) continue;
				int once = KatmanAnahtari.ilkel;
				boolean yetenek = !(e instanceof SavasYazilari.Yazi || e instanceof Efektler.AltinYazisi || e instanceof PingGorseli);
				if (yetenek) CIZ.baglamAc(e);
				try {
					e.ciz(CIZ);
				} finally {
					if (yetenek) CIZ.baglamKapat();
				}
				KatmanAnahtari.stilIlkel(e, KatmanAnahtari.ilkel - once);
			}
			CIZ.kareBitir();
			Gosterge.ciz(CIZ);
			if (!KatmanAnahtari.cubukKapali) Halkalar.ciz(CIZ); // Ar-Ge 23 A3 + A9 çekme sınırı (veri yoksa hiçbir şey)
			if (mac) {
				NexusGorseli.ciz(CIZ);
				if (!KatmanAnahtari.cubukKapali) MinyonGorseli.ciz(CIZ);
				if (!KatmanAnahtari.cubukKapali) SampiyonGorseli.ciz(CIZ);
				KuleGorseli.ciz(CIZ);
				KuleUyariGorseli.ciz(CIZ);
				if (!KatmanAnahtari.cubukKapali) MenzilHalkasi.ciz(CIZ);
			}
		});
	}

	/**
	 * Ar-Ge 27: aynı sahibin aynı stildeki yer efektleri birbirine biniyorsa bunlar tek bir alanın karolarıdır (Yıkık Kral'ın
	 * sis yolu, iz bırakan alanlar): her karoya takım kenarı çizilirse üst üste binen halka zinciri olur, kenar çizilmez.
	 */
	private static void karolariBul() {
		List<Efektler.Yer> yerler = null;
		for (Efekt e : AKTIF) {
			if (e instanceof Efektler.Yer y) {
				y.karo = false;
				if (yerler == null) yerler = new ArrayList<>();
				yerler.add(y);
			}
		}
		if (yerler == null || yerler.size() < 2) return;
		for (int i = 0; i < yerler.size(); i++) {
			Efektler.Yer a = yerler.get(i);
			for (int j = i + 1; j < yerler.size(); j++) {
				Efektler.Yer b = yerler.get(j);
				if (a.stil != b.stil || a.sahip != b.sahip) continue;
				double r = a.r + b.r;
				if (a.p.distanceToSqr(b.p) < r * r) a.karo = b.karo = true;
			}
		}
	}

	/** Dışarıdan efekt ekler (savaş sayıları gibi istemcide doğan efektler). */
	static void ekle(Efekt e) {
		AKTIF.add(e);
	}

	public static int aktifSayisi() {
		return AKTIF.size();
	}

	/**
	 * Testler (savaş okunabilirliği): canlı efektlerin dökümü, her biri {@code {stil, tür}}; tür: 0 mermi, 1 yer/alan
	 * (patlama, yer, kafes, sütun, düşen), 2 ışın/bağ, 3 varlığa bağlı, 4 savaş yazısı, 5 altın yazısı, 6 diğer. Salt okunur.
	 */
	public static List<int[]> efektDokumu() {
		List<int[]> r = new ArrayList<>(AKTIF.size());
		for (Efekt e : AKTIF) {
			int tur = e instanceof Efektler.Mermi ? 0
					: e instanceof Efektler.Patlama || e instanceof Efektler.Yer || e instanceof Efektler.Kafes || e instanceof Efektler.Sutun
							|| e instanceof Efektler.Dusen ? 1
					: e instanceof Efektler.Isin || e instanceof Efektler.Bag ? 2
					: e instanceof Efektler.VarlikEfekti ? 3
					: e instanceof SavasYazilari.Yazi ? 4
					: e instanceof Efektler.AltinYazisi ? 5 : 6;
			r.add(new int[] {e.stil, tur});
		}
		return r;
	}

	/** Testler: stil numarasını çizen sınıfın adı (şampiyonun {@code <Ad>Efektleri}; ortak stil "ORTAK"). */
	public static String stilSahibi(int stil) {
		StilCizici c = Stiller.bul(stil);
		return c == Stiller.ORTAK ? "ORTAK" : c.getClass().getSimpleName();
	}

	/** Testler için: çizilen altın yazılarının metinleri ve konumları ("+20@x,y,z"). */
	public static List<String> altinYazilari() {
		List<String> r = new java.util.ArrayList<>();
		for (Efekt e : AKTIF) {
			if (e instanceof Efektler.AltinYazisi a) r.add(a.metin + "@" + Math.round(a.p.x) + "," + Math.round(a.p.y) + "," + Math.round(a.p.z));
		}
		return r;
	}

	/** Bu kimlikli efekt (mermi, yer, ışın...) istemcide çiziliyor mu? (testler: savaş sisi) */
	public static boolean kimlikVar(int id) {
		return KIMLIKLI.containsKey(id);
	}

	/** Bu kimlikli efektin yaşı (tick); yoksa -1 (testler: sonradan görüşe giren alan kalan süresiyle gelir). */
	public static int yas(int id) {
		Efekt e = KIMLIKLI.get(id);
		return e == null ? -1 : e.yas;
	}

	private static Vec3 v(List<Float> s, int i) {
		return new Vec3(s.get(i), s.get(i + 1), s.get(i + 2));
	}

	/** Testler (EfektSahiplikTest): null değilse gelen her görsel paketi buraya da eklenir (ham biçim denetimi). */
	public static volatile List<GorselPayload> paketKaydi;

	/** Testler: bu kimlikli canlı efektin sahiplik bitleri; yoksa -1. */
	public static int sahipBitleri(int id) {
		Efekt e = KIMLIKLI.get(id);
		return e == null ? -1 : e.sahip;
	}

	/** Testler (EfektSahiplikTest, salt okunur): bu kimlikli canlı merminin konumu; mermi değilse ya da yoksa null. */
	public static Vec3 mermiKonumu(int id) {
		return KIMLIKLI.get(id) instanceof Efektler.Mermi m ? m.konum : null;
	}

	/** Testler için: beklenmeyen biçimde gelip atlanan görsel paketi sayısı. */
	public static volatile int bozukPaket;

	/**
	 * Sunucudan gelen görsel paketi. Sayı listesi beklenenden kısaysa (sürümü farklı sunucu, bozuk paket) efekt atlanır:
	 * eskiden {@code IndexOutOfBoundsException} ağ işleyicisinden fırlıyordu. Günlüğe yalnız ilki yazılır.
	 */
	static void ekle(GorselPayload p) {
		if (paketKaydi != null) paketKaydi.add(p);
		try {
			ekleIc(p);
		} catch (IndexOutOfBoundsException | NullPointerException ex) {
			if (bozukPaket++ == 0) {
				com.kuzencraft.sampiyonlar.Sampiyonlar.LOGGER.warn("Beklenmeyen biçimde görsel paketi atlandı (tür {}, stil {}, {} sayı): {}",
						p.tur(), p.stil(), p.sayilar().size(), ex.toString());
			}
		}
	}

	private static void ekleIc(GorselPayload p) {
		List<Float> s = p.sayilar();
		Efekt e = switch (p.tur()) {
			case TUR_MERMI -> {
				Efektler.Mermi m = new Efektler.Mermi(p.stil(), v(s, 0), v(s, 3), s.get(6), s.get(7), s.get(8), p.varlik(),
						s.size() > 9 && s.get(9) > 0.5F);
				if (s.size() > 11) {
					m.hizlanmaMesafe = s.get(10);
					m.sonHiz = s.get(11);
				}
				yield m;
			}
			case TUR_PATLAMA -> new Efektler.Patlama(p.stil(), v(s, 0), s.get(3), Math.round(s.get(4)));
			case TUR_YER -> new Efektler.Yer(p.stil(), v(s, 0), s.get(3), Math.round(s.get(4)));
			case TUR_KAFES -> new Efektler.Kafes(p.stil(), v(s, 0), s.get(3), Math.round(s.get(4)), Math.round(s.get(5)));
			case TUR_ISIN -> new Efektler.Isin(p.stil(), v(s, 0), v(s, 3), s.get(6), Math.round(s.get(7)));
			case TUR_SUTUN -> new Efektler.Sutun(p.stil(), v(s, 0), s.get(3), s.get(4), Math.round(s.get(5)));
			case TUR_VARLIK -> new Efektler.VarlikEfekti(p.stil(), p.varlik(), s.get(0), Math.round(s.get(1)));
			case TUR_DUSEN -> new Efektler.Dusen(p.stil(), v(s, 0), Math.round(s.get(3)), s.get(4));
			case TUR_BAG -> new Efektler.Bag(p.stil(), p.varlik(), Math.round(s.get(0)), Math.round(s.get(1)), s.get(2));
			case TUR_ALTIN -> new Efektler.AltinYazisi(v(s, 0), Math.round(s.get(3)));
			case TUR_PING -> {
				com.kuzencraft.sampiyonlar.client.PingIstemci.al(Math.round(s.get(3)), v(s, 0), p.varlik(), Math.round(s.get(4)));
				yield new PingGorseli(v(s, 0), Math.round(s.get(3)), p.varlik());
			}
			case TUR_TEMIZLE -> {
				AKTIF.clear();
				KIMLIKLI.clear();
				yield null;
			}
			case TUR_BITIR -> {
				Efekt hedef = KIMLIKLI.get(p.id());
				if (hedef != null) hedef.bitir(v(s, 0));
				yield null;
			}
			default -> null;
		};
		if (e == null) return;
		// Sis: görüşe sonradan giren süren efekt, temel sayılardan sonra geçen yaşıyla gelir (kalan süre doğru, evre doğru)
		int yasIndis = switch (p.tur()) {
			case TUR_PATLAMA, TUR_YER, TUR_DUSEN -> 5;
			case TUR_KAFES, TUR_SUTUN -> 6;
			case TUR_ISIN -> 8;
			case TUR_VARLIK -> 2;
			case TUR_BAG -> 3;
			default -> -1;
		};
		if (yasIndis > 0 && s.size() > yasIndis) e.yas = Math.max(0, Math.round(s.get(yasIndis)));
		e.id = p.id();
		e.sahip = p.sahip();
		AKTIF.add(e);
		if (e.id > 0) KIMLIKLI.put(e.id, e);
	}

	/** Tüm efektlerin temeli. */
	public abstract static class Efekt {
		public int id;
		/** Sahiplik bitleri ({@link GorselPayload#sahip}: takım + "kendi efektim"); istemcide doğan efektte 0. */
		public int sahip;
		public int yas;
		public int omur;
		public final int stil;
		/** Bu stilin çizicisi ({@link Stiller}): şampiyonun {@code client/efekt/stil/} altındaki sınıfı ya da ortak. */
		final StilCizici cizici;

		Efekt(int stil, int omur) {
			this.stil = stil;
			this.omur = omur;
			this.cizici = Stiller.bul(stil);
		}

		void tick() {
			yas++;
		}

		boolean canli() {
			return yas < omur;
		}

		/** Sunucu "bitti" dedi (mermi çarptı, alan erken patladı). */
		void bitir(Vec3 son) {
			omur = Math.min(omur, yas + 1);
		}

		/** Yaş (tick + kare kesri). */
		public float t(Ciz c) {
			return yas + c.kesir;
		}

		/** 0..1 ilerleme. */
		public float oran(Ciz c) {
			return Math.min(1, t(c) / Math.max(1, omur));
		}

		abstract void ciz(Ciz c);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("EfektMotoru.paketKaydi", () -> paketKaydi = null); } // sıfırlama defteri
}
