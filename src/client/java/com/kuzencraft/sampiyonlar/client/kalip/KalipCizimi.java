package com.kuzencraft.sampiyonlar.client.kalip;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.efekt.Ciz;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Kalıbın dünyadaki çizimi (Ar-Ge 13 §3): hafif, hayalet blok yok (birkaç yüz düz dörtgen). Çerçeve kare kutu değil, Vadi
 * maskesinin ({@link VadiMaskesi}) dış hattı: kurulumun gerçekten dokunacağı yer. Zeminde yarı saydam döşeme ve
 * 16 blokluk ızgara (maskenin içinde), kenarda aşağıdan yukarı solan perde ve parlak kenar çizgisi, köşelerde ışığı yükselen direkler, mavi/kırmızı
 * üs ve nexus işaretleri, kuleler, üç koridorun izi, epik çukurlar, üstte ölçü yazısı.
 * <p><b>Uzaktan görünmesi için:</b> alan 300 blok; görüş mesafesinin ötesindeki noktalar sisin içinde kaybolurdu. Kameradan
 * {@link #uzak}'tan öteye düşen her köşe kendi bakış ışını üzerinde kameraya çekilir: ekrandaki görüntüsü aynı kalır (izdüşüm
 * ışın boyunca değişmez), yalnız derinliği yakınlaşır. Bu kısımda ızgara sadeleşir (yalnız 64 blokta bir çizgi).
 * Kenarlar ve direkler ayrıca soluk "röntgen" katmanıyla arazinin arkasından da görünür.
 */
final class KalipCizimi {
	private KalipCizimi() {}

	/** Derinlik testli, yazmayan, yarı saydam, tam parlak, iki yüzlü (zemin döşemesi alttan da görünsün). */
	private static final RenderPipeline DERIN_P = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/kalip_derin"))
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withCull(false)
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build());
	/** Derinlik testsiz (arazinin arkasından da görünen soluk katman). */
	private static final RenderPipeline USTTE_P = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/kalip_ustte"))
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withCull(false)
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build());
	private static RenderType derinRt, ustteRt;

	/** Renkler (RGB). Çerçeve: açık camgöbeği; donuk: altın; onay gönderildi: yeşil. */
	static final int ACIK_RENK = 0x6FE8FF, DONUK_RENK = 0xFFD25A, GONDERILDI_RENK = 0x7CFF8A;
	private static final int MAVI = 0x4A9BFF, KIRMIZI = 0xFF5050, KORIDOR = 0xF2D27A, EJDER = 0xFF9A3C, BARON = 0xB57CFF,
			MEVCUT = 0xFF7A7A;
	/** Izgara aralığı ve kenar/ızgara parça boyu (blok). */
	private static final int IZGARA = 16;
	/** Ekranda en az genişlik: uzaklık × bu (≈ 2-3 piksel). */
	private static final double PIKSEL = 0.0028;
	/** Köşe direklerinin zeminden yüksekliği, perde yüksekliği. */
	private static final int DIREK = 40, PERDE = 8;
	/** Ortadaki ad/ölçü yazısının zeminden yüksekliği (nexus yazılarıyla çapraz bakışta çakışmasın diye yüksekte). */
	private static final int YAZI = 55;

	/** Bu karedeki kamera ve çekme sınırı. */
	private static Vec3 kam = Vec3.ZERO;
	private static Quaternionf kamYon = new Quaternionf();
	static double uzak = 128;

	/** Testler için: son karede çizilen dörtgen sayısı (derin + üstte). */
	static volatile int sonDortgen;

	static void init() {
		com.kuzencraft.sampiyonlar.client.efekt.IrisUyumu.bildir(DERIN_P, com.kuzencraft.sampiyonlar.client.efekt.IrisUyumu.SAYDAM);
		com.kuzencraft.sampiyonlar.client.efekt.IrisUyumu.bildir(USTTE_P, com.kuzencraft.sampiyonlar.client.efekt.IrisUyumu.SAYDAM);
		LevelRenderEvents.COLLECT_SUBMITS.register(KalipCizimi::ciz);
	}

	private static RenderType rt(RenderPipeline p, String ad) {
		return RenderType.create(ad, RenderSetup.builder(p).withTexture("Sampler0", Ciz.doku("beyaz")).useOverlay().sortOnUpload()
				.createRenderSetup());
	}

	private static void ciz(LevelRenderContext ctx) {
		if (!KalipModu.gorunur()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (derinRt == null) {
			derinRt = rt(DERIN_P, "sampiyonlar_kalip_derin");
			ustteRt = rt(USTTE_P, "sampiyonlar_kalip_ustte");
		}
		var kamera = ctx.levelState().cameraRenderState;
		kam = kamera.pos;
		kamYon = kamera.orientation;
		uzak = Math.max(24, mc.options.getEffectiveRenderDistance() * 16 * 0.7);
		float zaman = (mc.level.getGameTime() % 100000) + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);

		Tampon derin = new Tampon(), ustte = new Tampon();
		BlockPos k = KalipModu.koken();
		BoundingBox a = KalipModu.alan();
		int zemin = KalipModu.zemin();
		int renk = switch (KalipModu.durum()) {
			case GONDERILDI -> GONDERILDI_RENK;
			default -> KalipModu.donuk() ? DONUK_RENK : ACIK_RENK;
		};
		double x0 = a.minX(), x1 = a.maxX() + 1, z0 = a.minZ(), z1 = a.maxZ() + 1;
		double zy = zemin + 0.02;

		// Zemin döşemesi + ızgara: yalnız maskenin içi (karo/çizgi parçasının ortası maskedeyse; Vadi'nin gerçek dış hattı)
		int kx = k.getX(), kz = k.getZ();
		for (double x = x0; x < x1; x += IZGARA) {
			for (double z = z0; z < z1; z += IZGARA) {
				double xe = Math.min(x + IZGARA, x1), ze = Math.min(z + IZGARA, z1);
				if (!maskede(kx, kz, (x + xe) / 2, (z + ze) / 2)) continue;
				boolean yakin = mesafe((x + xe) / 2, zy, (z + ze) / 2) < uzak;
				int c = Ciz.renk(renk, yakin ? 0.10F : 0.07F, false);
				derin.dortgen(v(x, zy, z), v(xe, zy, z), v(xe, zy, ze), v(x, zy, ze), c, c, c, c);
			}
		}
		int izgaraRenk = Ciz.renk(renk, 0.35F, false);
		int sira = 0;
		for (double x = x0 + IZGARA; x < x1 - 0.5; x += IZGARA, sira++) {
			boolean ana = sira % 4 == 3;
			for (double z = z0; z < z1; z += IZGARA) {
				double ze = Math.min(z + IZGARA, z1);
				if (!maskede(kx, kz, x, (z + ze) / 2)) continue;
				if (!ana && mesafe(x, zy, (z + ze) / 2) > uzak) continue;
				cizgi(derin, v(x, zy + 0.01, z), v(x, zy + 0.01, ze), ana ? 0.12 : 0.07, izgaraRenk);
			}
		}
		sira = 0;
		for (double z = z0 + IZGARA; z < z1 - 0.5; z += IZGARA, sira++) {
			boolean ana = sira % 4 == 3;
			for (double x = x0; x < x1; x += IZGARA) {
				double xe = Math.min(x + IZGARA, x1);
				if (!maskede(kx, kz, (x + xe) / 2, z)) continue;
				if (!ana && mesafe((x + xe) / 2, zy, z) > uzak) continue;
				cizgi(derin, v(x, zy + 0.01, z), v(xe, zy + 0.01, z), ana ? 0.12 : 0.07, izgaraRenk);
			}
		}

		// Kenar: maskenin dış hattı boyunca perde + parlak çizgi (zeminde), soluk alt/üst çizgi (Vadi'nin dikey boyu)
		double alt = k.getY(), ust = k.getY() + a.getYSpan();
		List<Vec3[]> hat = hat(kx, kz);
		for (Vec3[] kenar : hat) {
			Vec3 p = kenar[0], q = kenar[1];
			double boy = Math.hypot(q.x - p.x, q.z - p.z);
			int parca = Math.max(1, (int) Math.ceil(boy / IZGARA));
			for (int j = 0; j < parca; j++) {
				Vec3 s = p.lerp(q, (double) j / parca), e = p.lerp(q, (double) (j + 1) / parca);
				int dip = Ciz.renk(renk, 0.30F, false), tepe = Ciz.renk(renk, 0, false);
				derin.dortgen(v(s.x, zy, s.z), v(e.x, zy, e.z), v(e.x, zy + PERDE, e.z), v(s.x, zy + PERDE, s.z), dip, dip, tepe, tepe);
				cizgi(derin, v(s.x, zy + 0.05, s.z), v(e.x, zy + 0.05, e.z), 0.25, Ciz.renk(renk, 1, false));
				cizgi(ustte, v(s.x, zy + 0.05, s.z), v(e.x, zy + 0.05, e.z), 0.25, Ciz.renk(renk, 0.28F, false));
				cizgi(derin, v(s.x, alt, s.z), v(e.x, alt, e.z), 0.08, Ciz.renk(renk, 0.45F, false));
				cizgi(derin, v(s.x, ust, s.z), v(e.x, ust, e.z), 0.08, Ciz.renk(renk, 0.45F, false));
			}
		}
		// Köşe direkleri (dış hattın kutu köşelerine en yakın noktaları): Vadi'nin dibinden zeminin 40 blok üstüne, içinde yukarı akan ışık
		for (Vec3 c : direkler(kx, kz, x0, z0, x1, z1)) {
			direk(derin, ustte, c.x, c.z, alt, zemin + DIREK, 0.5, renk, 0.9F);
			for (int n = 0; n < 2; n++) {
				double t = ((zaman / 50.0) + n * 0.5) % 1.0;
				double y = alt + t * (zemin + DIREK - alt);
				cizgi(derin, v(c.x, y, c.z), v(c.x, y + 3, c.z), 0.8, Ciz.renk(0xFFFFFF, (float) (1 - t) * 0.9F, false));
			}
		}

		// Bu dünyada zaten kurulu bir Vadi varsa onun alanı soluk kırmızı çerçeve (yeni yerleşim onu kaldırır/çakışır)
		VadiYerlesimi mevcut = VadiAlani.istemciYerlesimi();
		if (mevcut != null && !mevcut.ayriBoyut() && mevcut.dunya().equals(mc.level.dimension().identifier().toString())) {
			double my = mevcut.ky() + mevcut.zemin() + 0.03;
			for (Vec3[] kenar : hat(mevcut.kx(), mevcut.kz())) {
				Vec3 p = kenar[0].add(0, my, 0), q = kenar[1].add(0, my, 0);
				int parca = Math.max(1, (int) Math.ceil(p.distanceTo(q) / IZGARA));
				for (int j = 0; j < parca; j++) {
					cizgi(derin, p.lerp(q, (double) j / parca), p.lerp(q, (double) (j + 1) / parca), 0.15, Ciz.renk(MEVCUT, 0.6F, false));
				}
			}
		}

		// Vadi işaretleri (yerel → dünya: + köken)
		VadiSemasi sema = VadiSemasi.al();
		double iy = zemin + 0.06;
		for (List<Vec3> kor : sema.koridorlar) {
			for (int i = 0; i + 1 < kor.size(); i++) {
				Vec3 p = kor.get(i), q = kor.get(i + 1);
				double boy = Math.hypot(q.x - p.x, q.z - p.z);
				int parca = Math.max(1, (int) Math.ceil(boy / IZGARA));
				for (int j = 0; j < parca; j++) {
					double t0 = (double) j / parca, t1 = (double) (j + 1) / parca;
					serit(derin, v(k.getX() + p.x + (q.x - p.x) * t0, iy, k.getZ() + p.z + (q.z - p.z) * t0),
							v(k.getX() + p.x + (q.x - p.x) * t1, iy, k.getZ() + p.z + (q.z - p.z) * t1), 3.0, Ciz.renk(KORIDOR, 0.55F, false));
				}
			}
		}
		for (VadiSemasi.Isaret is : sema.isaretler) {
			double x = k.getX() + is.x(), z = k.getZ() + is.z();
			int tr = Takimlar.MAVI.equals(is.takim()) ? MAVI : KIRMIZI;
			switch (is.tur()) {
				case NEXUS -> {
					direk(derin, ustte, x, z, zemin, zemin + 45, 1.2, tr, 0.85F);
					halka(derin, x, iy, z, 6, 0.3, Ciz.renk(tr, 0.9F, false));
				}
				case US -> halka(derin, x, iy, z, 9, 0.35, Ciz.renk(tr, 0.9F, false));
				case KULE -> direk(derin, ustte, x, z, zemin, zemin + 10, 0.6, tr, 0.85F);
				case INHIBITOR -> {
					direk(derin, ustte, x, z, zemin, zemin + 6, 0.5, tr, 0.85F);
					halka(derin, x, iy, z, 2.5, 0.2, Ciz.renk(tr, 0.8F, false));
				}
				case EJDER -> halka(derin, x, iy, z, 7, 0.3, Ciz.renk(EJDER, 0.85F, false));
				case BARON -> halka(derin, x, iy, z, 7, 0.3, Ciz.renk(BARON, 0.85F, false));
			}
		}

		SubmitNodeCollector top = ctx.submitNodeCollector();
		PoseStack poz = ctx.poseStack();
		sonDortgen = derin.dortgen + ustte.dortgen;
		if (derin.dortgen > 0) top.submitCustomGeometry(poz, derinRt, derin::yaz);
		if (ustte.dortgen > 0) top.submitCustomGeometry(poz, ustteRt, ustte::yaz);

		// Yazılar: ortada ad + ölçü, nexusların üstünde takım
		double ox = (x0 + x1) / 2, oz = (z0 + z1) / 2;
		yazi(top, poz, new Vec3(ox, zemin + YAZI, oz), I18n.get(KalipModu.tanim().metin("sampiyonlar.kalip.ad")), 0xFF000000 | DONUK_RENK, 1.6F, 0);
		yazi(top, poz, new Vec3(ox, zemin + YAZI, oz),
				I18n.get("sampiyonlar.kalip.olcu", a.getXSpan(), a.getZSpan(), a.getYSpan()), 0xFFFFFFFF, 1.2F, 1);
		for (VadiSemasi.Isaret is : sema.isaretler) {
			if (is.tur() != VadiSemasi.Tur.NEXUS) continue;
			boolean mavi = Takimlar.MAVI.equals(is.takim());
			yazi(top, poz, new Vec3(k.getX() + is.x(), zemin + 47, k.getZ() + is.z()),
					I18n.get(mavi ? "sampiyonlar.kalip.mavi_us" : "sampiyonlar.kalip.kirmizi_us"), 0xFF000000 | (mavi ? MAVI : KIRMIZI), 1.1F, 0);
		}
	}

	// --- Maske ---------------------------------------------------------------------------------------------------------

	/** Dünya noktası (x, z) kökeni (kx, kz) olan kalıbın maskesinde mi? */
	private static boolean maskede(int kx, int kz, double x, double z) {
		return VadiMaskesi.icinde(KalipModu.tanim(), (int) Math.floor(x) - kx, (int) Math.floor(z) - kz);
	}

	/** Maskenin dış hattı, dünya koordinatında kenarlar (y = 0; {@link VadiMaskesi#disHat}). */
	static List<Vec3[]> hat(int kx, int kz) {
		List<Vec3[]> l = new java.util.ArrayList<>();
		for (double[][] halka : VadiMaskesi.disHat(KalipModu.tanim())) {
			for (int i = 0; i < halka.length; i++) {
				double[] p = halka[i], q = halka[(i + 1) % halka.length];
				l.add(new Vec3[] {v(kx + p[0], 0, kz + p[1]), v(kx + q[0], 0, kz + q[1])});
			}
		}
		return l;
	}

	/** Direklerin yeri: kutunun dört köşesine en yakın dış hat noktaları (en büyük halkada). */
	private static List<Vec3> direkler(int kx, int kz, double x0, double z0, double x1, double z1) {
		List<double[][]> hat = VadiMaskesi.disHat(KalipModu.tanim());
		List<Vec3> l = new java.util.ArrayList<>();
		double[][] koseler = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
		if (hat.isEmpty()) {
			for (double[] c : koseler) l.add(v(c[0], 0, c[1]));
			return l;
		}
		for (double[] c : koseler) {
			double[] en = null;
			double ed = Double.MAX_VALUE;
			for (double[] p : hat.get(0)) {
				double d = Math.hypot(kx + p[0] - c[0], kz + p[1] - c[1]);
				if (d < ed) {
					ed = d;
					en = p;
				}
			}
			l.add(v(kx + en[0], 0, kz + en[1]));
		}
		return l;
	}

	// --- Yapı taşları ------------------------------------------------------------------------------------------------

	private static Vec3 v(double x, double y, double z) {
		return new Vec3(x, y, z);
	}

	private static double mesafe(double x, double y, double z) {
		double dx = x - kam.x, dy = y - kam.y, dz = z - kam.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Ekranda en az birkaç piksel kalan genişlik. */
	private static double genislik(Vec3 p, double w) {
		return Math.max(w, mesafe(p.x, p.y, p.z) * PIKSEL);
	}

	/** Kameraya dönük çizgi (a→b şerit), her ucun genişliği kendi uzaklığına göre. */
	private static void cizgi(Tampon t, Vec3 a, Vec3 b, double w, int argb) {
		Vec3 yon = b.subtract(a);
		if (yon.lengthSqr() < 1.0E-8) return;
		Vec3 orta = a.add(b).scale(0.5);
		Vec3 yan = yon.cross(kam.subtract(orta));
		if (yan.lengthSqr() < 1.0E-10) yan = yon.cross(new Vec3(0, 1, 0));
		if (yan.lengthSqr() < 1.0E-10) yan = new Vec3(1, 0, 0);
		yan = yan.normalize();
		Vec3 ya = yan.scale(genislik(a, w) / 2), yb = yan.scale(genislik(b, w) / 2);
		t.dortgen(a.subtract(ya), a.add(ya), b.add(yb), b.subtract(yb), argb, argb, argb, argb);
	}

	/** Zemine yatık şerit (koridor izi). */
	private static void serit(Tampon t, Vec3 a, Vec3 b, double w, int argb) {
		Vec3 yon = new Vec3(b.x - a.x, 0, b.z - a.z);
		if (yon.lengthSqr() < 1.0E-8) return;
		Vec3 yan = new Vec3(-yon.z, 0, yon.x).normalize();
		Vec3 ya = yan.scale(genislik(a, w) / 2), yb = yan.scale(genislik(b, w) / 2);
		t.dortgen(a.subtract(ya), a.add(ya), b.add(yb), b.subtract(yb), argb, argb, argb, argb);
	}

	/** Dikey direk: derin katmanda parlak, üstte katmanda soluk (arazinin arkasından da görünür). */
	private static void direk(Tampon derin, Tampon ustte, double x, double z, double y0, double y1, double w, int rgb, float alfa) {
		double boy = y1 - y0;
		int parca = Math.max(1, (int) Math.ceil(boy / IZGARA));
		for (int i = 0; i < parca; i++) {
			Vec3 a = v(x, y0 + boy * i / parca, z), b = v(x, y0 + boy * (i + 1) / parca, z);
			cizgi(derin, a, b, w, Ciz.renk(rgb, alfa, false));
			cizgi(ustte, a, b, w, Ciz.renk(rgb, alfa * 0.3F, false));
		}
	}

	private static void halka(Tampon t, double x, double y, double z, double r, double w, int argb) {
		int n = 24;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
			cizgi(t, v(x + Math.cos(a0) * r, y, z + Math.sin(a0) * r), v(x + Math.cos(a1) * r, y, z + Math.sin(a1) * r), w, argb);
		}
	}

	/**
	 * Kameraya dönük yazı (duvar arkasından da görünür), uzaksa {@link #uzak}'a çekilir; ekranda aşağı yukarı sabit boy.
	 * @param satir 0 = üst satır, 1 = altındaki
	 */
	private static void yazi(SubmitNodeCollector top, PoseStack poz, Vec3 p0, String metin, int argb, float olcek, int satir) {
		Font font = Minecraft.getInstance().font;
		var dizi = FormattedCharSequence.forward(metin, Style.EMPTY);
		Vec3 r = p0.subtract(kam);
		double d = r.length();
		if (d > uzak) r = r.scale(uzak / d);
		float m = (float) r.length();
		float o = 0.025F * olcek * Math.max(1, m / 8F);
		poz.pushPose();
		poz.translate((float) r.x, (float) r.y, (float) r.z);
		poz.rotate(kamYon);
		poz.scale(o, -o, o);
		top.submitText(poz, -font.width(dizi) / 2F, satir * (font.lineHeight + 3), dizi, true,
				Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, argb, 0x70000000, 0);
		poz.popPose();
	}

	/**
	 * Bir karede biriken dörtgenler; köşeler kameraya göreli, {@link #uzak}'tan ötedekiler kendi bakış ışını üzerinde
	 * kameraya çekilmiş (ekrandaki yeri aynı). Tek {@code submitCustomGeometry} çağrısıyla yazılır.
	 */
	private static final class Tampon {
		private float[] konum = new float[256 * 12];
		private int[] renk = new int[256 * 4];
		int dortgen;

		void dortgen(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
			if (dortgen * 12 + 12 > konum.length) {
				konum = Arrays.copyOf(konum, konum.length * 2);
				renk = Arrays.copyOf(renk, renk.length * 2);
			}
			int i = dortgen * 12;
			koy(i, a);
			koy(i + 3, b);
			koy(i + 6, c);
			koy(i + 9, d);
			int j = dortgen * 4;
			renk[j] = ca;
			renk[j + 1] = cb;
			renk[j + 2] = cc;
			renk[j + 3] = cd;
			dortgen++;
		}

		private void koy(int i, Vec3 p) {
			double x = p.x - kam.x, y = p.y - kam.y, z = p.z - kam.z;
			double d = Math.sqrt(x * x + y * y + z * z);
			if (d > uzak) {
				double s = uzak / d;
				x *= s;
				y *= s;
				z *= s;
			}
			konum[i] = (float) x;
			konum[i + 1] = (float) y;
			konum[i + 2] = (float) z;
		}

		void yaz(PoseStack.Pose pose, VertexConsumer b) {
			for (int q = 0; q < dortgen; q++) {
				for (int k = 0; k < 4; k++) {
					int i = q * 12 + k * 3;
					b.addVertex(pose, konum[i], konum[i + 1], konum[i + 2]).setColor(renk[q * 4 + k])
							.setUv(k == 1 || k == 2 ? 1 : 0, k >= 2 ? 0 : 1).setOverlay(OverlayTexture.NO_OVERLAY)
							.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
				}
			}
		}
	}
}
