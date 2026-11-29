package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.dizlik;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DerinDalgic;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Derin Dalgıç: ağır dalgıç giysili dev; başı tümden örten yuvarlak bakır kask (önde parlayan yeşil cam), koyu çelik zırh,
 * kurşun ağırlıklar, sırtta iki hava tankı, midyeli omuzluklar; elde iki elle taşınan dev çapa. Doku ve çapa
 * {@code araclar/model/derin_dalgic.py} (128x128 ek parça, 64x64 çapa), skin {@code araclar/skin/derin_dalgic.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kask (artı biçimli iki yuvarlatma katı + kubbe), cıvatalı ön çerçeve + cam kabarcığı, yan camlar,
 *       tepede vana; bakır yaka, perçinli çelik zırh, kurşun ağırlıklı kemer (önde ve arkada ikişer ağırlık), iki hava tankı
 *       + kapakları, kaska çıkan hortum; yuvarlak çelik omuzluk + midyeler + sarkan yosun, dirsek halkası, bakır eldiven;
 *       kurşun tabanlı çizme, dizlik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: çapa göğsün önünde çapraz.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla ağır dikey / çapraz; Q {@link #CAPA_ATMA} (çapayı başının arkasına kurup 0,25 sn'de
 *       iki elle öne fırlatır); W {@link #GOGUS_GERME} (kollar yana, göğüs ileri: kabuğu toplar); E yere vurma (dalgalar);
 *       R {@link #DIP_SAPLAMA} (çapayı göğe kaldırıp 0,46 sn'de önündeki yere saplar); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DerinDalgic.class)
public final class DerinDalgicModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("derin_dalgic");
		m.duzVurus(Klipler.AGIR_DIKEY).sirayla(Klipler.AGIR_CAPRAZ);
		m.yuva(0, CAPA_ATMA).onizleme(0.25F, 0.42F, 0.65F);
		m.yuva(1, GOGUS_GERME).onizleme(0.15F, 0.35F, 0.7F);
		m.yuva(2, Klipler.YERE_VURMA).onizleme(0.25F, 0.42F, 0.7F);
		m.yuva(3, DIP_SAPLAMA).onizleme(0.35F, 0.47F, 0.75F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi derin_dalgic.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kask = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -9.5F, -5, 10, 10, 10)           // kask
				.texOffs(40, 0).addBox(-5.5F, -8.5F, -4, 11, 7, 8)          // yana yuvarlatma
				.texOffs(78, 0).addBox(-4, -8.5F, -5.5F, 8, 7, 11)          // öne / arkaya yuvarlatma
				.texOffs(0, 20).addBox(-4, -10.5F, -4, 8, 1, 8)             // kubbe
				.texOffs(32, 20).addBox(-3.5F, -7.5F, -6.5F, 7, 7, 1)       // cıvatalı ön çerçeve + cam
				.texOffs(48, 20).addBox(-1.5F, -5.5F, -7, 3, 3, 1)          // cam kabarcığı
				.texOffs(56, 20).addBox(-1, -12, -1, 2, 2, 2);              // vana
		ayna(kask, false, 64, 20, -6, -6, -1.5F, 1, 3, 3);                   // yan camlar
		ayna(kask, true, 64, 20, -6, -6, -1.5F, 1, 3, 3);
		kok.addOrReplaceChild("kafa", kask, PartPose.ZERO);

		CubeListBuilder govde = CubeListBuilder.create()
				.texOffs(72, 20).addBox(-5.5F, -1, -4, 11, 2, 8)            // bakır yaka
				.texOffs(0, 30).addBox(-4.5F, 1, -3, 9, 9, 6)               // çelik zırh
				.texOffs(30, 30).addBox(-5, 9.5F, -3.5F, 10, 2, 7)          // kemer
				.texOffs(92, 30).addBox(-0.5F, -4, 5, 1, 5, 1);             // tanktan kaska hortum
		for (boolean sol : new boolean[] {false, true}) {
			ayna(govde, sol, 64, 30, -4, 10.5F, -4.5F, 3, 3, 1);           // önde kurşun ağırlık
			ayna(govde, sol, 64, 30, -4, 10.5F, 3.5F, 3, 3, 1);            // arkada kurşun ağırlık
			ayna(govde, sol, 72, 30, -3.5F, 1, 3, 3, 10, 3);               // hava tankı
			ayna(govde, sol, 84, 30, -3, 0, 3.5F, 2, 1, 2);                // tank kapağı
		}
		kok.addOrReplaceChild("govde", govde, PartPose.ZERO);

		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kolKutu = ayna(CubeListBuilder.create(), sol, 56, 46, -4, 5.5F, -3, 6, 5, 6);  // bakır eldiven
			ayna(kolKutu, sol, 80, 46, -3.5F, 3, -2.5F, 5, 2, 5);                                         // dirsek halkası
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolKutu, PartPose.ZERO);
			PartDefinition omuz = InsanParcalari.omuzluk(kol, sol, 0, 46, 1, false, true);
			CubeListBuilder deniz = ayna(CubeListBuilder.create(), sol, 100, 46, -4.5F, -4.4F, -1.5F, 2, 1, 2); // midye
			ayna(deniz, sol, 100, 46, -2, -4.4F, 1, 2, 1, 2);
			ayna(deniz, sol, 108, 46, -6.6F, 0.5F, -1.5F, 1, 4, 1);                                      // sarkan yosun
			omuz.addOrReplaceChild("deniz", deniz, PartPose.ZERO);
			CubeListBuilder bacak = ayna(CubeListBuilder.create(), sol, 0, 72, -2.5F, 7.5F, -3, 5, 4, 6);  // ağır çizme
			ayna(bacak, sol, 22, 72, -3, 11, -3.5F, 6, 1, 7);                                             // kurşun taban
			dizlik(bacak, sol, 48, 72);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacak, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 128);
	}

	// --- Kendi klipleri (süreler derin_dalgic.json → mcKlipSuresi) ------------------------------------------------------

	/**
	 * Çapa atma (Q, 0,6 sn): çapayı iki elle başının arkasına kurar, gövde geriye gerilir (0,25); 0,42'de (0,25 sn = gecikme)
	 * öne fırlatır, çapa kolun uzantısı; gövde öne düşer, toparlanma.
	 */
	public static final Klip CAPA_ATMA = Klip.ozel("capa_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -168, -10, 0), kd(0.42F, -76, -14, 0), k(0.65F, -70, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -40, 0, 0), kd(0.42F, -86, 0, 0), k(0.65F, -84, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -176, 22, 0), kd(0.42F, -82, 26, 0), k(0.65F, -76, 24, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -12, 0, 0), kd(0.42F, 16, 0, 0), k(0.65F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.25F, 0, 0, 1), p(0.42F, 0, 0, -1.5F), p(0.65F, 0, 0, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -16, 0, 0), k(0.42F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 10, 0, 0), k(0.42F, -24, 0, 0), k(0.65F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -8, 0, 0), k(0.42F, 18, 0, 0), k(0.65F, 15, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Göğüs germe (W, 0,6 sn): çapalı kol ve boş kol yana açılır, göğüs ileri, baş geri (kabuğu toplar), toparlanma. */
	public static final Klip GOGUS_GERME = Klip.ozel("gogus_germe", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -12, 0, 52), k(0.7F, -10, 0, 50), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, -70, 0, 0), k(0.7F, -70, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -12, 0, -58), k(0.7F, -10, 0, -55), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, -10, 0, 0), k(0.7F, -8, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, -22, 0, 0), k(0.7F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, 0, 0, 10), k(0.7F, 0, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 0, 0, -10), k(0.7F, 0, 0, -10), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dibe saplama (R, 1,0 sn): çapayı iki elle göğe kaldırır, gövde geriye (0-0,35); 0,46'da (0,46 sn = gecikme) çapayı
	 * önündeki yere saplar (çapa kolun uzantısı), çöker; 0,75'e dek tutar, toparlanma.
	 */
	public static final Klip DIP_SAPLAMA = Klip.ozel("dip_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.35F, -172, -10, 0), kd(0.47F, -44, -18, 0), k(0.75F, -42, -18, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.35F, -86, 0, 0), kd(0.47F, -88, 0, 0), k(0.75F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, -182, 20, 0), kd(0.47F, -56, 30, 0), k(0.75F, -54, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.35F, -12, 0, 0), kd(0.47F, 28, 0, 0), k(0.75F, 24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.35F, 0, 0.6F, 0), p(0.47F, 0, -2.2F, -1), p(0.75F, 0, -2, -1), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, -28, 0, 0), k(0.47F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.47F, -34, 0, 6), k(0.75F, -30, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.47F, 22, 0, -6), k(0.75F, 20, 0, -6), k(1, 0, 0, 0)))
			.build());
}
