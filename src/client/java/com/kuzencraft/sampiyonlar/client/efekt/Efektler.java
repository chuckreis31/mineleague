package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.champion.GorselEfekt.*;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.saydam;

import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru.Efekt;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Efekt türleri (durum, hareket, ortak hesaplar) ve şampiyona ait olmayan görünümler. Her tür çizimi stilinin
 * çizicisine ({@link StilCizici}, {@link Stiller}) yollar; şampiyonların görünümleri {@code client/efekt/stil/} altında
 * şampiyon başına bir dosyadadır, buraya şampiyon stili eklenmez. Türün {@code ortak(...)} yöntemi ortak stilleri
 * (otomatik saldırı, kapalı kule...) ve varsayılan görünümü çizer. Görsel tasarım notları: docs/GORSEL_NOTLARI.md.
 * Renkler 0xRRGGBB; saydamlık {@link Ciz#renk} ile verilir.
 */
public final class Efektler {
	private Efektler() {}

	public static final float TAM = (float) (Math.PI * 2);

	/** Yumuşak aç-kapa: ilk {@code ac} ve son {@code kapa} oranında 0→1→0. */
	public static float solma(float oran, float ac, float kapa) {
		float a = ac <= 0 ? 1 : Math.min(1, oran / ac);
		float b = kapa <= 0 ? 1 : Math.min(1, (1 - oran) / kapa);
		return Math.max(0, Math.min(a, b));
	}

	/** Gökkuşağı rengi (0..1 ton). */
	public static int gokkusagi(float ton) {
		return Mth.hsvToRgb(((ton % 1) + 1) % 1, 0.65F, 1.0F) & 0xFFFFFF;
	}

	/**
	 * Kameraya dönük kara insan silüeti (gölge kopyaları): arkada mor-kızıl hale, önde koyu gövde, kızıl göz.
	 * @param alfa 0..1 görünürlük
	 */
	public static void siluet(Ciz c, Vec3 taban, float boy, float alfa) {
		double dx = c.kamera.x - taban.x, dz = c.kamera.z - taban.z;
		float aci = (float) Math.atan2(dx, -dz);
		c.dikey(katki("siluet"), taban.add(0, -0.08, 0), boy * 0.62F, boy * 1.1F, aci, 0, renk(0x9A2AD8, 0.55F * alfa, true));
		c.dikey(saydam("siluet"), taban, boy * 0.5F, boy, aci, 0, renk(0x0C0814, 0.9F * alfa, false));
		c.kure(katki("parilti"), taban.add(0, boy * 0.86, 0), boy * 0.16F, 0, renk(0xFF2A3A, alfa, true));
	}

	// =========================================================================================
	// MERMİ: istemcide simüle edilen uçan küre + iz
	// =========================================================================================
	public static final class Mermi extends Efekt {
		public double hiz;
		public final float boyut;
		/** Sunucudaki {@code Mermi.hizlan}: bu kadar yol gidince hız {@link #sonHiz}'a çıkar (Mega Roket). */
		public double hizlanmaMesafe = Double.MAX_VALUE, sonHiz, gidilen;
		public final int takipId;
		public Vec3 konum, onceki, hizVek;
		public double kalan;
		public boolean durdu;
		public int durmaYasi;
		public final boolean geriDonen;
		public boolean donuyor;
		public final ArrayDeque<Vec3> iz = new ArrayDeque<>();
		public final Vec3 bas;

		Mermi(int stil, Vec3 bas, Vec3 yon, double hiz, double menzil, float boyut, int takipId, boolean geriDonen) {
			super(stil, 20 * 30);
			this.geriDonen = geriDonen;
			this.hiz = hiz;
			this.boyut = boyut;
			this.takipId = takipId;
			this.bas = bas;
			this.konum = bas;
			this.onceki = bas;
			this.hizVek = yon.normalize().scale(hiz);
			this.kalan = menzil;
		}

		@Override
		void tick() {
			super.tick();
			onceki = konum;
			if (durdu) {
				if (!iz.isEmpty()) iz.removeLast();
				if (yas - durmaYasi > 8) omur = yas;
				return;
			}
			if (takipId >= 0 && (!geriDonen || donuyor) && Minecraft.getInstance().level != null) {
				Entity e = Minecraft.getInstance().level.getEntity(takipId);
				if (e != null) {
					Vec3 hedef = geriDonen ? e.getEyePosition().add(0, -0.4, 0) : e.getBoundingBox().getCenter();
					hizVek = hedef.subtract(konum).normalize().scale(hiz);
					if (geriDonen && hedef.distanceToSqr(konum) < 1.0) durdur(konum);
				}
			}
			konum = konum.add(hizVek);
			kalan -= hiz;
			gidilen += hiz;
			if (gidilen >= hizlanmaMesafe) {
				hizVek = hizVek.normalize().scale(sonHiz);
				hiz = sonHiz;
				hizlanmaMesafe = Double.MAX_VALUE;
			}
			if (geriDonen && kalan <= 0 && !donuyor) {
				donuyor = true;
				kalan = 200;
			}
			iz.addFirst(konum);
			while (iz.size() > 10) iz.removeLast();
			if (kalan <= 0) durdur(konum);
		}

		void durdur(Vec3 son) {
			if (durdu) return;
			durdu = true;
			durmaYasi = yas;
			konum = son;
			onceki = son;
		}

		@Override
		void bitir(Vec3 son) {
			durdur(son);
		}

		@Override
		void ciz(Ciz c) {
			Vec3 p = durdu ? konum : onceki.add(konum.subtract(onceki).scale(c.kesir));
			float t = t(c);
			float gorunur = durdu ? Math.max(0, 1 - (yas - durmaYasi + c.kesir) / 4F) : 1;
			cizici.mermi(c, this, p, t, gorunur);
			if (yonAtisi()) c.mermiSahipligi(p, boyut, gorunur); // Ar-Ge 27 tur 6: kimin mermisi (dost mavi düz, rakip kesikli)
		}

		/**
		 * Yön atışı (skillshot): takipsiz ya da sahibine geri dönen mermi. Takipli mermi (normal vuruş, hedefli yetenek)
		 * hedefine gider, sahiplik işareti almaz (kalabalıkta halka yığını olmasın).
		 */
		public boolean yonAtisi() {
			return stil != STIL_OTOMATIK && (takipId < 0 || geriDonen);
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#mermi} buraya düşer). */
		public void ortak(Ciz c, Vec3 p, float t, float gorunur) {
			switch (stil) {
				case STIL_OTOMATIK -> {
					// Otomatik saldırı mermisi: küçük, sıcak beyaz top + kısa iz
					izCiz(c, p, 0xFFE0A0, 0.18F, "isin");
					c.kure(katki("parilti"), p, 0.7F, 0, renk(0xFFE8C0, 0.9F * gorunur, true));
					c.kure(katki("yildiz"), p, 0.45F, t * 0.4F, renk(0xFFFFFF, gorunur, true));
				}
				default -> c.kure(katki("parilti"), p, boyut, 0, renk(0xFFFFFF, gorunur, true));
			}
		}

		/** Mermi arkasında solan şerit. */
		public void izCiz(Ciz c, Vec3 bas, int rgb, float genislik, String doku) {
			Vec3 onceki = bas;
			int i = 0;
			for (Vec3 q : iz) {
				float a = 1 - (i + 1) / (float) (iz.size() + 1);
				c.serit(katki(doku), onceki, q, genislik * (0.4F + 0.6F * a), renk(rgb, a * 0.8F, true), 0, 1, 0);
				onceki = q;
				i++;
			}
		}
	}

	// =========================================================================================
	// PATLAMA: kısa, büyüyüp sönen çarpma/flaş
	// =========================================================================================
	/** Kazanılan altın: ölen birimin başında altın renkli "+N", 1,5 sn'de yükselip söner (yalnız alan oyuncu görür). */
	static final class AltinYazisi extends Efekt {
		final Vec3 p;
		final String metin;

		AltinYazisi(Vec3 p, int miktar) {
			super(0, 30);
			this.p = p;
			this.metin = "+" + miktar;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c);
			float sonme = o < 0.6F ? 1 : 1 - (o - 0.6F) / 0.4F;
			int alfa = Math.round(255 * sonme);
			if (alfa < 10) return;
			// İlk anda hafif büyük çıkar (vuruş hissi), sonra normal boya iner
			float olcek = 0.8F + 0.3F * Math.max(0, 1 - o * 5);
			c.yazi(p.add(0, 0.9 * Math.sqrt(o), 0), metin, alfa << 24 | 0xFFD23A, olcek);
		}
	}

	public static final class Patlama extends Efekt {
		public final Vec3 p;
		public final float boyut;

		Patlama(int stil, Vec3 p, float boyut, int sure) {
			super(stil, Math.max(2, sure));
			this.p = p;
			this.boyut = boyut;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c), t = t(c);
			float buyu = 0.5F + 0.7F * (float) Math.sqrt(o);
			float sonme = 1 - o * o;
			cizici.patlama(c, this, o, t, buyu, sonme);
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#patlama} buraya düşer). */
		public void ortak(Ciz c, float o, float t, float buyu, float sonme) {
			if (stil == com.kuzencraft.sampiyonlar.champion.GorselEfekt.STIL_YAPI_PATLAMA) {
				// Yıkılan kule/inhibitör/Nexus: eflatun kubbe + altın kenar (içerik setinden bağımsız)
				Vec3 m = p.add(0, boyut * 0.35, 0);
				c.kure(katki("parilti"), m, boyut * 2.4F * buyu, 0, renk(0xE040FF, sonme, true));
				c.kure(katki("halka_kalin"), m, boyut * 2.2F * buyu, 0, renk(0xFFA040, sonme * 0.9F, true));
				c.kure(katki("patlama"), m, boyut * 1.8F * buyu, t * 0.05F, renk(0xFFFFFF, sonme * 0.7F, true));
				c.yatay(katki("halka_kalin"), p.add(0, 0.05, 0), boyut * 1.1F * buyu, 0, renk(0xFF9A40, sonme, true));
				return;
			}
			c.kure(katki("patlama"), p, boyut * buyu, 0, renk(0xFFFFFF, sonme, true));
		}
	}

	// =========================================================================================
	// YER: yere çizilen alan / uyarı / iz
	// =========================================================================================
	public static final class Yer extends Efekt {
		public final Vec3 p;
		public final float r;
		/** Aynı sahibin aynı stildeki başka yer efektine biniyor: bileşik alanın karosu, takım kenarı yok ({@link EfektMotoru}). */
		boolean karo;

		Yer(int stil, Vec3 p, float r, int sure) {
			super(stil, Math.max(1, sure));
			this.p = p.add(0, 0.04, 0);
			this.r = r;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c), t = t(c);
			cizici.yer(c, this, o, t);
			if (!karo) c.takimKenari(p, r, solma(o, 0.04F, 0.12F)); // Ar-Ge 27: alan kimin (dost mavi düz, rakip kırmızı kesikli)
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#yer} buraya düşer). */
		public void ortak(Ciz c, float o, float t) {
			c.yatay(katki("halka_ince"), p, r, 0, renk(0xFFFFFF, 1 - o, true));
		}
	}

	// =========================================================================================
	// KAFES: Kara Büyücü'nün Olay Ufku (kıvrılan halka → bant + 6 diken)
	// =========================================================================================
	public static final class Kafes extends Efekt {
		public final Vec3 p;
		public final float r;
		public final int gecikme;

		Kafes(int stil, Vec3 p, float r, int gecikme, int sure) {
			super(stil, gecikme + sure);
			this.p = p.add(0, 0.05, 0);
			this.r = r;
			this.gecikme = gecikme;
		}

		@Override
		void ciz(Ciz c) {
			cizici.kafes(c, this, t(c));
			c.takimKenari(p, r, solma(oran(c), 0.04F, 0.12F)); // Ar-Ge 27: alan kimin
		}

		/** Varsayılan (tek) kafes görünümü ({@link StilCizici#kafes} buraya düşer). */
		public void ortak(Ciz c, float t) {
			if (t < gecikme) {
				// Oluşum: ince, dönen, kalınlaşan mor halka
				float g = t / gecikme;
				c.yatay(katki("halka_ince"), p, r * 1.1F, t * 0.15F, renk(0xA050FF, 0.4F + 0.6F * g, true));
				c.yatay(saydam("halka_kalin"), p.add(0, -0.01, 0), r * 1.1F, -t * 0.1F, renk(0x2A0A4A, 0.6F * g, false));
				return;
			}
			float aktif = t - gecikme, sure = omur - gecikme;
			float s = solma(aktif / sure, 0.08F, 0.12F);
			float yuksel = Math.min(1, aktif / 6F); // dikenler yerden yükselir
			// Yerde kalın parlayan bant + koyu iç kenar
			c.yatay(saydam("halka_kalin"), p, r * 1.12F, 0, renk(0x1A0630, 0.8F * s, false));
			c.yatay(katki("halka_kalin"), p.add(0, 0.01, 0), r * 1.12F, t * 0.02F, renk(0xA050FF, s, true));
			// Alçak, akan mor enerji duvarı
			c.silindir(katki("duvar"), p, r, 1.1F * yuksel, 32, renk(0x8A3CFF, 0.55F * s, true), 6, -t * 0.03F);
			// 6 hafif kıvrık diken, uçlarında turuncu ışık
			for (int i = 0; i < 6; i++) {
				float a = i * TAM / 6 + 0.26F;
				Vec3 taban = p.add(Math.cos(a) * r, 0, Math.sin(a) * r);
				float boy = 2.2F * yuksel;
				float yanAci = a + (float) Math.PI / 2;
				c.dikey(saydam("diken"), taban, 0.7F, boy, yanAci, 0.25F, renk(0xFFFFFF, s, false));
				c.dikey(saydam("diken"), taban, 0.7F, boy, a, 0.0F, renk(0xFFFFFF, s, false));
				Vec3 uc = taban.add(Math.cos(a) * Math.sin(0.25) * boy, Math.cos(0.25) * boy, Math.sin(a) * Math.sin(0.25) * boy);
				c.kure(katki("parilti"), uc, 0.55F + 0.1F * Mth.sin(t * 0.5F + i), 0, renk(0xFF9A3A, s, true));
			}
		}
	}

	// =========================================================================================
	// IŞIN: iki nokta arası (uyarı çizgisi, lazer)
	// =========================================================================================
	public static final class Isin extends Efekt {
		public final Vec3 a, b;
		public final float genislik;

		Isin(int stil, Vec3 a, Vec3 b, float genislik, int sure) {
			super(stil, Math.max(1, sure));
			this.a = a;
			this.b = b;
			this.genislik = genislik;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c), t = t(c);
			float uzunluk = (float) a.distanceTo(b);
			c.isinIzleBasla(a, b);
			cizici.isin(c, this, o, t, uzunluk);
			c.isinSahipligi(solma(o, 0.03F, 0.12F)); // Ar-Ge 27 tur 6: kimin ışını (yalnız stilin çizdiği eksen aralığında)
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#isin} buraya düşer). */
		public void ortak(Ciz c, float o, float t, float uzunluk) {
			c.serit(katki("isin"), a, b, genislik, renk(0xFFFFFF, 1 - o, true), 0, uzunluk / 4, 0);
		}
	}

	// =========================================================================================
	// SÜTUN: gökten inen ışık
	// =========================================================================================
	public static final class Sutun extends Efekt {
		public final Vec3 p;
		public final float r, h;

		Sutun(int stil, Vec3 p, float r, float h, int sure) {
			super(stil, Math.max(1, sure));
			this.p = p;
			this.r = r;
			this.h = h;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c), t = t(c);
			float s = 1 - o;
			cizici.sutun(c, this, o, t, s);
			c.takimKenari(p.add(0, 0.04, 0), r, solma(o, 0.04F, 0.15F)); // Ar-Ge 27: alan kimin
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#sutun} buraya düşer). */
		public void ortak(Ciz c, float o, float t, float s) {
			c.silindir(katki("duvar"), p, r, h, 20, renk(0xFFE8A0, s, true), 3, -t * 0.08F);
			c.silindir(katki("duvar"), p, r * 0.5F, h, 12, renk(0xFFFFFF, s, true), 2, -t * 0.12F);
		}
	}

	// =========================================================================================
	// VARLIK: bir varlığın etrafında, onu takip eden efekt
	// =========================================================================================
	public static final class VarlikEfekti extends Efekt {
		public final int varlikId;
		public final float boyut;

		VarlikEfekti(int stil, int varlikId, float boyut, int sure) {
			super(stil, Math.max(1, sure));
			this.varlikId = varlikId;
			this.boyut = boyut;
		}

		@Override
		void ciz(Ciz c) {
			var level = Minecraft.getInstance().level;
			Entity e = level == null ? null : level.getEntity(varlikId);
			if (e == null) return;
			// Görünmezlikteki başka bir oyuncunun efektleri onu ele vermesin
			if (e != Minecraft.getInstance().player && com.kuzencraft.sampiyonlar.client.EfektDurumu.gizli(e)) return;
			Vec3 taban = e.getPosition(c.kesir);
			float h = e.getBbHeight(), o = oran(c), t = t(c);
			float s = solma(o, 0.1F, 0.15F);
			cizici.varlik(c, this, e, taban, h, o, t, s);
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#varlik} buraya düşer). */
		public void ortak(Ciz c, Entity e, Vec3 taban, float h, float o, float t, float s) {
			switch (stil) {
				case STIL_KULE_KAPALI -> {
					// Devre dışı kule: tepede dönen kara bulut, içinde çakan mavi kıvılcım
					Vec3 tepe = taban.add(0, h + 0.8, 0);
					c.kure(saydam("patlama"), tepe, 2.4F, t * 0.05F, renk(0x202838, 0.8F * s, false));
					c.kure(katki("simsek"), tepe, 1.6F, t * 0.7F, renk(0x80C0FF, s * (0.5F + 0.5F * Mth.sin(t * 0.9F)), true));
					c.yatay(katki("halka_kalin"), taban.add(0, 0.06, 0), e.getBbWidth() * 0.7F + 0.4F, t * 0.1F, renk(0x4A70C0, 0.7F * s, true));
				}
				default -> c.yatay(katki("halka_ince"), taban.add(0, 0.05, 0), boyut, t * 0.05F, renk(0xFFFFFF, s, true));
			}
		}
	}

	// =========================================================================================
	// DÜŞEN: gökten yere inen küre (Karanlık Madde)
	// =========================================================================================
	public static final class Dusen extends Efekt {
		public final Vec3 yer;
		public final float boyut;

		Dusen(int stil, Vec3 yer, int sure, float boyut) {
			super(stil, Math.max(1, sure));
			this.yer = yer;
			this.boyut = boyut;
		}

		@Override
		void ciz(Ciz c) {
			float o = oran(c), t = t(c);
			float yukseklik = 16 * (1 - o * o);
			Vec3 p = yer.add(0, 0.6 + yukseklik, 0);
			cizici.dusen(c, this, p, o, t);
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#dusen} buraya düşer). */
		public void ortak(Ciz c, Vec3 p, float o, float t) {
			// Arkasında yukarı doğru koyu iz
			c.serit(katki("isin"), p, p.add(0, 3.5, 0), boyut * 0.8F, renk(0x6A2AC8, 0.7F, true), t * 0.2F, 1, 0);
			c.kure(katki("parilti"), p, boyut * 2.0F, 0, renk(0x9A40FF, 0.9F, true));
			c.kure(saydam("karanlik_kure"), p, boyut, t * 0.2F, renk(0xFFFFFF, 1, false));
		}
	}

	// =========================================================================================
	// BAĞ: iki varlık arasında, ikisini takip eden zincir / ip / ışık
	// =========================================================================================
	public static final class Bag extends Efekt {
		public final int aId, bId;
		public final float kalinlik;

		Bag(int stil, int aId, int bId, int sure, float kalinlik) {
			super(stil, Math.max(1, sure));
			this.aId = aId;
			this.bId = bId;
			this.kalinlik = kalinlik;
		}

		@Override
		void ciz(Ciz c) {
			var level = Minecraft.getInstance().level;
			if (level == null) return;
			Entity ea = level.getEntity(aId), eb = level.getEntity(bId);
			if (ea == null || eb == null) return;
			Vec3 a = ea.getPosition(c.kesir).add(0, ea.getBbHeight() * 0.6, 0);
			Vec3 b = eb.getPosition(c.kesir).add(0, eb.getBbHeight() * 0.55, 0);
			// Kendi gözünden: başlangıcı aşağı indir ki bağ kameranın içinden geçmesin
			if (Ciz.kendiGozunden(ea)) a = a.add(0, -0.5, 0);
			float o = oran(c), t = t(c), s = solma(o, 0.05F, 0.2F);
			float uz = (float) a.distanceTo(b);
			cizici.bag(c, this, a, b, o, t, s, uz);
		}

		/** Şampiyona ait olmayan stiller ve varsayılan görünüm ({@link StilCizici#bag} buraya düşer). */
		public void ortak(Ciz c, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
			if (stil == STIL_BAG) {
				ip(c, a, b, t, s, uz, kalinlik, 0xC8B4FF, 0xFFFFFF);
				return;
			}
			c.serit(katki("isin"), a, b, kalinlik, renk(0xFFFFFF, s, true), 0, 1, 0);
		}

		/**
		 * Ortak Bag ipi (şampiyon çizicileri de renk vererek kullanır): iki uç arası hafifçe sarkan, boyunca akan nabızlı ip;
		 * uçlarda küçük düğüm. @param dis dış parıltı rengi @param ic iç çekirdek rengi
		 */
		public static void ip(Ciz c, Vec3 a, Vec3 b, float t, float s, float uz, float kalinlik, int dis, int ic) {
			int n = Mth.clamp((int) (uz * 1.5F), 4, 24);
			double sarkma = Math.min(0.6, uz * 0.04);
			Vec3 onceki = a;
			for (int i = 1; i <= n; i++) {
				float k = i / (float) n;
				Vec3 p = a.lerp(b, k).add(0, -sarkma * 4 * k * (1 - k) + Math.sin(t * 0.25F + k * 9) * 0.04, 0);
				// Nabız: ipin boyunca kayan parlak dalga
				float nabiz = 0.55F + 0.45F * (float) Math.max(0, Math.sin(k * 6.2832F * 1.5F - t * 0.35F));
				c.serit(katki("isin"), onceki, p, kalinlik * 2.2F, renk(dis, 0.45F * s * nabiz, true), 0, 1, 0);
				c.serit(katki("isin"), onceki, p, kalinlik * 0.7F, renk(ic, 0.9F * s, true), 0, 1, 0);
				onceki = p;
			}
			c.kure(katki("parilti"), a, kalinlik * 3.5F, t * 0.1F, renk(dis, 0.7F * s, true));
			c.kure(katki("parilti"), b, kalinlik * 3.5F, -t * 0.1F, renk(dis, 0.7F * s, true));
		}
	}
}
