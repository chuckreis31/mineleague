package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Efekt çizim yapı taşları. Her kare {@link EfektMotoru} tarafından doldurulur; efektler bu yöntemlerle çizer.
 * <ul>
 *   <li>{@link #kure} — kameraya dönük kare (parlayan küre, yıldız, patlama)</li>
 *   <li>{@link #serit} — iki nokta arası, kameraya dönük kalın şerit (ışın, iz, kılıç izi)</li>
 *   <li>{@link #yatay} — yere yatay çizilen kare (alan, halka, yanık)</li>
 *   <li>{@link #dikey} — Y ekseni etrafında döndürülmüş dikey kare (diken, kanat)</li>
 *   <li>{@link #silindir} — dikey halka duvar (kafes, rüzgar duvarı, kasırga)</li>
 * </ul>
 * İki karışım modu var: <b>katkı</b> (ışık gibi üst üste toplanır, parlar; siyah = görünmez) ve
 * <b>saydam</b> (normal yarı saydam, tam parlak; koyu renkler için).
 */
public final class Ciz {
	public SubmitNodeCollector toplayici;
	public PoseStack poz;
	public Vec3 kamera;
	public Quaternionf kameraYon;
	/** Kare arası kesir (0..1). */
	public float kesir;
	/** Akan dokular için oyun zamanı (tick + kesir). */
	public float zaman;

	private static final Map<Identifier, RenderType> KATKI = new HashMap<>();
	private static final Map<Identifier, RenderType> SAYDAM = new HashMap<>();
	private static final Map<String, Identifier> DOKU = new HashMap<>();

	public static Identifier doku(String ad) {
		return DOKU.computeIfAbsent(ad, a -> Sampiyonlar.id("textures/efekt/" + a + ".png"));
	}

	/**
	 * Parlayan (katkı) mod: vanilla "energy swirl" ile aynı (toplamalı karışım, tam parlak) ama DERİNLİK YAZMAZ.
	 * Böylece üst üste binen parlak katmanlar birbirini kesmez (yerdeki halka + daire + yıldız gibi).
	 */
	private static final RenderPipeline PARLAK = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENERGY_SWIRL_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/parlak_efekt"))
			.withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build());

	public static RenderType katki(String doku) {
		return KATKI.computeIfAbsent(doku(doku), d -> RenderType.create("sampiyonlar_parlak",
				RenderSetup.builder(PARLAK).withTexture("Sampler0", d).useLightmap().sortOnUpload().createRenderSetup()));
	}

	public static RenderType saydam(String doku) {
		return SAYDAM.computeIfAbsent(doku(doku), RenderTypes::entityTranslucentEmissive);
	}

	/**
	 * Opak, tam parlak (ışıktan etkilenmez) ve DERİNLİK YAZAN mod: üst üste binen düz parçalar (can çubuğu zemini + dolgu)
	 * için. {@link #saydam} derinlik yazmaz ve dörtgenleri merkez uzaklığına göre sıralar; yakından bakınca kenardaki
	 * dolgu parçaları ortadaki zeminden "uzak" sayılıp zeminin altında kalıyordu. Burada önde olan, sıradan bağımsız önde
	 * kalır. Alfa yok sayılır (doku alfası 0,1 altıysa kesilir).
	 */
	private static final RenderPipeline OPAK_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/opak_parlak"))
			.withShaderDefine("ALPHA_CUTOUT", 0.1F)
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withCull(false)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.build());
	private static final Map<Identifier, RenderType> OPAK = new HashMap<>();

	public static RenderType opak(String doku) {
		return OPAK.computeIfAbsent(doku(doku), d -> RenderType.create("sampiyonlar_opak",
				RenderSetup.builder(OPAK_PIPELINE).withTexture("Sampler0", d).useOverlay().createRenderSetup()));
	}

	/**
	 * Her şeyin önünde çizilen düz renk (derinlik testi yok, yazmaz; saydam aşamada, uzaktan yakına sıralı): can çubukları
	 * için (LoL'deki gibi gövdenin ya da önündeki birimin arkasında kalmaz). Sıralama dörtgen merkezine göre olduğundan
	 * ÜST ÜSTE BİNEN dörtgenler çizme; yan yana döşe ({@link CanCubugu}).
	 */
	private static final RenderPipeline USTTE_PIPELINE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
			.withLocation(Sampiyonlar.id("pipeline/ustte_parlak"))
			.withShaderDefine("ALPHA_CUTOUT", 0.1F)
			.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER1)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withCull(false)
			.withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
			.build());
	private static final Map<Identifier, RenderType> USTTE = new HashMap<>();

	static {
		// Gölgelendirici (Iris) açıkken de çizilsin
		IrisUyumu.bildir(PARLAK, IrisUyumu.PARLAK);
		IrisUyumu.bildir(OPAK_PIPELINE, IrisUyumu.OPAK);
		IrisUyumu.bildir(USTTE_PIPELINE, IrisUyumu.SAYDAM);
	}

	public static RenderType ustte(String doku) {
		return ustte(doku(doku));
	}

	/** {@link #ustte(String)}, efekt klasörü dışındaki bir dokuyla (ör. şampiyon portresi). Doku başına önbellekli. */
	public static RenderType ustte(Identifier doku) {
		return USTTE.computeIfAbsent(doku, d -> RenderType.create("sampiyonlar_ustte",
				RenderSetup.builder(USTTE_PIPELINE).withTexture("Sampler0", d).useOverlay().sortOnUpload().createRenderSetup()));
	}

	/**
	 * Düz dörtgen: {@code merkez + sag·x + ust·y}, x ∈ [x0, x1], y ∈ [y0, y1] ({@code sag} ve {@code ust} birim vektör).
	 * Yan yana dörtgenler aynı tabanla kurulursa kenarları tam çakışır (aralarında boşluk/bindirme olmaz).
	 */
	public void dortgen(RenderType rt, Vec3 merkez, Vec3 sag, Vec3 ust, double x0, double x1, double y0, double y1, int argb) {
		Vec3 m = merkez.subtract(kamera);
		Vec3 p00 = m.add(sag.scale(x0)).add(ust.scale(y0)), p10 = m.add(sag.scale(x1)).add(ust.scale(y0));
		Vec3 p11 = m.add(sag.scale(x1)).add(ust.scale(y1)), p01 = m.add(sag.scale(x0)).add(ust.scale(y1));
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			v(b, pose, (float) p00.x, (float) p00.y, (float) p00.z, 0, 1, argb);
			v(b, pose, (float) p10.x, (float) p10.y, (float) p10.z, 1, 1, argb);
			v(b, pose, (float) p11.x, (float) p11.y, (float) p11.z, 1, 0, argb);
			v(b, pose, (float) p01.x, (float) p01.y, (float) p01.z, 0, 0, argb);
		});
	}

	/** Renk + saydamlık. Katkı modunda saydamlık parlaklığa çevrilir (karışım alfayı kullanmaz). */
	public static int renk(int rgb, float alfa, boolean katki) {
		alfa = Math.max(0, Math.min(1, alfa));
		if (katki) {
			int r = (int) (((rgb >> 16) & 0xFF) * alfa), g = (int) (((rgb >> 8) & 0xFF) * alfa), b = (int) ((rgb & 0xFF) * alfa);
			return 0xFF000000 | (r << 16) | (g << 8) | b;
		}
		return ((int) (alfa * 255) << 24) | (rgb & 0xFFFFFF);
	}

	private static void v(VertexConsumer b, PoseStack.Pose p, float x, float y, float z, float u, float vv, int argb) {
		b.addVertex(p, x, y, z).setColor(argb).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
	}

	/** Kameraya çok yakın efektler ekranı kaplamasın: 0,6 bloktan yakında görünmez, 1,8 bloğa kadar solar. */
	private float yakinlik(Vec3 p) {
		double d = p.distanceTo(kamera);
		return (float) Math.max(0, Math.min(1, (d - 0.6) / 1.2));
	}

	private static int olcekle(int argb, float f) {
		if (f >= 1) return argb;
		int a = (int) (((argb >>> 24) & 0xFF) * f), r = (int) (((argb >> 16) & 0xFF) * f);
		int g = (int) (((argb >> 8) & 0xFF) * f), b = (int) ((argb & 0xFF) * f);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/**
	 * Kameraya dönük yazı (isim etiketi gibi), duvar arkasından da görünür. Uzaktayken küçülüp okunmaz olmasın diye
	 * 8 bloktan ötede mesafeyle büyür (ekranda aşağı yukarı sabit boy, LoL'deki altın yazısı gibi).
	 * @param olcek 1 = isim etiketi boyu
	 */
	public void yazi(Vec3 p, String metin, int argb, float olcek) {
		var font = net.minecraft.client.Minecraft.getInstance().font;
		var satir = net.minecraft.network.chat.Component.literal(metin).getVisualOrderText();
		float mesafe = (float) p.distanceTo(kamera);
		float k = 0.025F * olcek * Math.max(1, mesafe / 8F);
		poz.pushPose();
		poz.translate((float) (p.x - kamera.x), (float) (p.y - kamera.y), (float) (p.z - kamera.z));
		poz.rotate(kameraYon);
		poz.scale(k, -k, k);
		toplayici.submitText(poz, -font.width(satir) / 2F, 0, satir, true, net.minecraft.client.gui.Font.DisplayMode.SEE_THROUGH,
				LightCoordsUtil.FULL_BRIGHT, argb, 0, 0);
		poz.popPose();
	}

	/** Kameraya dönük kare. @param boyut kenar uzunluğu (blok) @param donme ekran düzleminde dönme (radyan) */
	public void kure(RenderType rt, Vec3 p, float boyut, float donme, int argb0) {
		float yakin = yakinlik(p);
		if (yakin <= 0) return;
		int argb = olcekle(argb0, yakin);
		poz.pushPose();
		poz.translate((float) (p.x - kamera.x), (float) (p.y - kamera.y), (float) (p.z - kamera.z));
		poz.rotate(kameraYon);
		if (donme != 0) poz.rotate(Axis.ZP.rotation(donme));
		poz.scale(boyut, boyut, boyut);
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			v(b, pose, -0.5F, -0.5F, 0, 0, 1, argb);
			v(b, pose, 0.5F, -0.5F, 0, 1, 1, argb);
			v(b, pose, 0.5F, 0.5F, 0, 1, 0, argb);
			v(b, pose, -0.5F, 0.5F, 0, 0, 0, argb);
		});
		poz.popPose();
	}

	/**
	 * İki nokta arası, kameraya dönük şerit. Doku: U uzunluk boyunca (tekrarlanır), V genişlik boyunca.
	 * @param u0 başlangıç U (kaydırmak için zamanla değiştir) @param uUzunluk dokunun kaç kez tekrarlanacağı
	 * @param yanKaydir şeridi yan yönde kaydır (ışının kenar renkleri için, blok)
	 */
	public void serit(RenderType rt, Vec3 a, Vec3 b, float genislik, int argb, float u0, float uUzunluk, float yanKaydir) {
		Vec3 yon = b.subtract(a);
		if (yon.lengthSqr() < 1.0E-6) return;
		Vec3 orta = a.add(b).scale(0.5);
		Vec3 kameraya = kamera.subtract(orta);
		Vec3 yan = yon.cross(kameraya);
		if (yan.lengthSqr() < 1.0E-8) yan = yon.cross(new Vec3(0, 1, 0));
		if (yan.lengthSqr() < 1.0E-8) yan = new Vec3(1, 0, 0);
		yan = yan.normalize();
		Vec3 k = yan.scale(genislik / 2);
		Vec3 kay = yan.scale(yanKaydir);
		Vec3 a1 = a.add(kay).subtract(k).subtract(kamera), a2 = a.add(kay).add(k).subtract(kamera);
		Vec3 b1 = b.add(kay).subtract(k).subtract(kamera), b2 = b.add(kay).add(k).subtract(kamera);
		float u1 = u0 + uUzunluk;
		toplayici.submitCustomGeometry(poz, rt, (pose, buf) -> {
			v(buf, pose, (float) a1.x, (float) a1.y, (float) a1.z, u0, 0, argb);
			v(buf, pose, (float) a2.x, (float) a2.y, (float) a2.z, u0, 1, argb);
			v(buf, pose, (float) b2.x, (float) b2.y, (float) b2.z, u1, 1, argb);
			v(buf, pose, (float) b1.x, (float) b1.y, (float) b1.z, u1, 0, argb);
		});
	}

	/**
	 * Hacimli ışın: {@code a}→{@code b} ekseni etrafında {@code kenar} yüzlü tüp. Her açıdan (ışının içinden bakarken bile)
	 * dolu görünür. Kameraya çok yakın başlangıç ileri kaydırılır. Doku: U uzunluk boyunca, V yüz boyunca.
	 * @param yanKaydir tüpü ışına dik, yatay yönde kaydır (kenar renkleri için)
	 */
	public void tup(RenderType rt, Vec3 a0, Vec3 b, float yaricap, int kenar, int argb, float u0, float uUzunluk, float yanKaydir) {
		Vec3 yon = b.subtract(a0);
		double boy = yon.length();
		if (boy < 1.0E-4) return;
		Vec3 e = yon.scale(1 / boy);
		// Kameraya 1,5 bloktan yakın başlangıcı ileri al
		Vec3 a = a0;
		double t = kamera.subtract(a0).dot(e);
		if (t > -1.5 && t < boy && kamera.distanceTo(a0.add(e.scale(Math.max(0, t)))) < yaricap + 1.0) {
			double ileri = Math.max(0, t) + 1.5;
			if (ileri >= boy) return;
			a = a0.add(e.scale(ileri));
		}
		Vec3 yukari = Math.abs(e.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
		Vec3 x = e.cross(yukari).normalize(), y = x.cross(e).normalize();
		Vec3 kay = x.scale(yanKaydir);
		Vec3 ka = a.add(kay).subtract(kamera), kb = b.add(kay).subtract(kamera);
		float u1 = u0 + uUzunluk * (float) (a.distanceTo(b) / boy);
		toplayici.submitCustomGeometry(poz, rt, (pose, buf) -> {
			for (int i = 0; i < kenar; i++) {
				double t0 = i * Math.PI * 2 / kenar, t1 = (i + 1) * Math.PI * 2 / kenar;
				Vec3 o0 = x.scale(Math.cos(t0) * yaricap).add(y.scale(Math.sin(t0) * yaricap));
				Vec3 o1 = x.scale(Math.cos(t1) * yaricap).add(y.scale(Math.sin(t1) * yaricap));
				v(buf, pose, (float) (ka.x + o0.x), (float) (ka.y + o0.y), (float) (ka.z + o0.z), u0, 0, argb);
				v(buf, pose, (float) (ka.x + o1.x), (float) (ka.y + o1.y), (float) (ka.z + o1.z), u0, 1, argb);
				v(buf, pose, (float) (kb.x + o1.x), (float) (kb.y + o1.y), (float) (kb.z + o1.z), u1, 1, argb);
				v(buf, pose, (float) (kb.x + o0.x), (float) (kb.y + o0.y), (float) (kb.z + o0.z), u1, 0, argb);
			}
		});
	}

	/** Zemine yatay şerit (iki uç arası, yatay genişlik). Doku: U uzunluk boyunca, V genişlik boyunca. */
	public void zeminSerit(RenderType rt, Vec3 a, Vec3 b, float genislik, int argb, float u0, float uUzunluk) {
		Vec3 yon = new Vec3(b.x - a.x, 0, b.z - a.z);
		if (yon.lengthSqr() < 1.0E-6) return;
		Vec3 yan = new Vec3(-yon.z, 0, yon.x).normalize().scale(genislik / 2);
		Vec3 a1 = a.subtract(yan).subtract(kamera), a2 = a.add(yan).subtract(kamera);
		Vec3 b1 = b.subtract(yan).subtract(kamera), b2 = b.add(yan).subtract(kamera);
		float u1 = u0 + uUzunluk;
		toplayici.submitCustomGeometry(poz, rt, (pose, buf) -> {
			v(buf, pose, (float) a1.x, (float) a1.y, (float) a1.z, u0, 0, argb);
			v(buf, pose, (float) a2.x, (float) a2.y, (float) a2.z, u0, 1, argb);
			v(buf, pose, (float) b2.x, (float) b2.y, (float) b2.z, u1, 1, argb);
			v(buf, pose, (float) b1.x, (float) b1.y, (float) b1.z, u1, 0, argb);
		});
	}

	/** İki zemin noktası arasında dikey panel (rüzgar perdesi). U: a→b boyunca (tekrarlanır), V: üst (0) → alt (1). */
	public void panel(RenderType rt, Vec3 a, Vec3 b, float yukseklik, int argb, float u0, float uUzunluk) {
		Vec3 ka = a.subtract(kamera), kb = b.subtract(kamera);
		float u1 = u0 + uUzunluk;
		toplayici.submitCustomGeometry(poz, rt, (pose, buf) -> {
			v(buf, pose, (float) ka.x, (float) ka.y, (float) ka.z, u0, 1, argb);
			v(buf, pose, (float) kb.x, (float) kb.y, (float) kb.z, u1, 1, argb);
			v(buf, pose, (float) kb.x, (float) kb.y + yukseklik, (float) kb.z, u1, 0, argb);
			v(buf, pose, (float) ka.x, (float) ka.y + yukseklik, (float) ka.z, u0, 0, argb);
		});
	}

	/** Bu varlık kameranın kendisi mi ve birinci şahıs mı? (kendi gövdene çizilen efektler ekranı kaplamasın) */
	public static boolean kendiGozunden(net.minecraft.world.entity.Entity e) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
	}

	/** Yere yatay kare (merkezli, kenarı 2×yarıçap). */
	public void yatay(RenderType rt, Vec3 m, float yaricap, float donme, int argb) {
		float c = (float) Math.cos(donme) * yaricap, s = (float) Math.sin(donme) * yaricap;
		float x = (float) (m.x - kamera.x), y = (float) (m.y - kamera.y), z = (float) (m.z - kamera.z);
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			v(b, pose, x - c + s, y, z - s - c, 0, 0, argb);
			v(b, pose, x - c - s, y, z - s + c, 0, 1, argb);
			v(b, pose, x + c - s, y, z + s + c, 1, 1, argb);
			v(b, pose, x + c + s, y, z + s - c, 1, 0, argb);
		});
	}

	/**
	 * Dikey kare: tabanı {@code taban}'da, Y etrafında {@code aci} kadar dönmüş, üst kısmı {@code egim} kadar
	 * (radyan, dışa doğru) yatık. Diken, kanat, rüzgar perdesi parçası için.
	 */
	public void dikey(RenderType rt, Vec3 taban, float genislik, float yukseklik, float aci, float egim, int argb) {
		float yx = (float) Math.cos(aci), yz = (float) Math.sin(aci); // genişlik yönü
		float dx = -yz, dz = yx;                                       // dışa doğru
		float h = genislik / 2;
		float ex = (float) Math.sin(egim) * yukseklik, ey = (float) Math.cos(egim) * yukseklik;
		float x = (float) (taban.x - kamera.x), y = (float) (taban.y - kamera.y), z = (float) (taban.z - kamera.z);
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			v(b, pose, x - yx * h, y, z - yz * h, 0, 1, argb);
			v(b, pose, x + yx * h, y, z + yz * h, 1, 1, argb);
			v(b, pose, x + yx * h + dx * ex, y + ey, z + yz * h + dz * ex, 1, 0, argb);
			v(b, pose, x - yx * h + dx * ex, y + ey, z - yz * h + dz * ex, 0, 0, argb);
		});
	}

	/** Dikey silindir duvar. Doku: U çevre boyunca ({@code uTekrar} kez), V yukarıdan (0) aşağıya (1). */
	public void silindir(RenderType rt, Vec3 taban, float yaricap, float yukseklik, int parca, int argb, float uTekrar, float uKaydir) {
		float x0 = (float) (taban.x - kamera.x), y0 = (float) (taban.y - kamera.y), z0 = (float) (taban.z - kamera.z);
		toplayici.submitCustomGeometry(poz, rt, (pose, b) -> {
			for (int i = 0; i < parca; i++) {
				double a0 = i * Math.PI * 2 / parca, a1 = (i + 1) * Math.PI * 2 / parca;
				float xa = x0 + (float) Math.cos(a0) * yaricap, za = z0 + (float) Math.sin(a0) * yaricap;
				float xb = x0 + (float) Math.cos(a1) * yaricap, zb = z0 + (float) Math.sin(a1) * yaricap;
				float ua = uKaydir + uTekrar * i / parca, ub = uKaydir + uTekrar * (i + 1) / parca;
				v(b, pose, xa, y0, za, ua, 1, argb);
				v(b, pose, xb, y0, zb, ub, 1, argb);
				v(b, pose, xb, y0 + yukseklik, zb, ub, 0, argb);
				v(b, pose, xa, y0 + yukseklik, za, ua, 0, argb);
			}
		});
	}
}
