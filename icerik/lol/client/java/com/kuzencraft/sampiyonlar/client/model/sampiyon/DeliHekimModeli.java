package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.DeliHekim;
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
 * Deli Hekim: dev cüsseli, kel kaçık hekim; tek camı büyük kayışlı gözlük, öne taşan dişli çene, lekeli önlük, şişkin pazılar,
 * lastik eldivenler, sırtta iki yeşil iksir tüpü; elde paslı kemik testeresi. Doku ve testere {@code araclar/model/deli_hekim.py}
 * (128x64 ek parça, 64x64 testere), skin {@code araclar/skin/deli_hekim.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: gözlük kayışı + büyük büyüteç camı + küçük cam, alt çene + dişler; boyun-omuz kası, gövdeyi saran
 *       önlük + dizlere inen önlük eteği (bacakla açılır), kemer + iki şırınga, sırtta iki iksir tüpü (pirinç kapak) + kayış;
 *       şişkin pazı, lastik eldiven, lastik çizme.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}: testere yanda, ağız öne-aşağı.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla ağır çapraz / kılıç savurma; Q {@link #TESTERE_ATMA} (testereyi başının arkasına kurup
 *       0,38'de öne fırlatır); W {@link #SOK_SARSILMA} (elleri göğsüne vurup elektrikle iki kez sarsılır); E {@link #KEMIK_SALLAMA}
 *       (testereyi omuz üstüne kaldırıp sallar), güçlenen vuruşu ağır indirme ({@code ozel}, sunucuda
 *       {@code DeliHekim.saldiriIsabet}); R {@link #IGNE_BATIRMA} (sol eliyle göğsüne şırınga batırıp kollarını açarak gerilir);
 *       geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DeliHekim.class)
public final class DeliHekimModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("deli_hekim");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.KILIC_SAVURMA);
		m.yuva(0, TESTERE_ATMA).onizleme(0.25F, 0.38F, 0.6F);
		m.yuva(1, SOK_SARSILMA).onizleme(0.18F, 0.27F, 0.45F);
		m.yuva(2, KEMIK_SALLAMA).onizleme(0.3F, 0.5F, 0.7F);
		m.yuva(3, IGNE_BATIRMA).onizleme(0.25F, 0.55F, 0.8F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(DeliHekim.ANIM_DARBE, Klipler.AGIR_INDIRME).onizleme(0.15F, 0.3F, 0.55F);
	}

	/** Ek parçalar (doku yerleşimi deli_hekim.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -5, -4.5F, 9, 1, 9)           // gözlük kayışı
				.texOffs(36, 0).addBox(-4, -5.5F, -5.2F, 4, 4, 1)          // büyük büyüteç camı (sağ göz)
				.texOffs(46, 0).addBox(1, -4.5F, -4.8F, 3, 2, 1)           // küçük cam (sol göz)
				.texOffs(54, 0).addBox(-4, -1.8F, -4.6F, 8, 3, 1),         // öne taşan alt çene + dişler
				PartPose.ZERO);

		CubeListBuilder govdeKutu = CubeListBuilder.create()
				.texOffs(0, 10).addBox(-4.5F, 0, -2.5F, 9, 11, 5)          // lekeli önlük
				.texOffs(28, 10).addBox(-5, -1.5F, -2, 10, 2, 4)           // boyun-omuz kası
				.texOffs(56, 10).addBox(-5, 8, -3, 10, 2, 6)               // kemer
				.texOffs(48, 18).addBox(-4, 3, 4.8F, 8, 2, 1);             // tüp kayışı
		for (boolean sol : new boolean[] {false, true}) {
			ayna(govdeKutu, sol, 88, 10, -4.6F, 7, -3.5F, 1, 3, 1);       // kemerde şırınga
			ayna(govdeKutu, sol, 28, 16, -3.2F, 0.5F, 2.8F, 2, 7, 2);     // iksir tüpü
			ayna(govdeKutu, sol, 36, 16, -3.7F, -0.5F, 2.3F, 3, 1, 3);    // üst kapak
			ayna(govdeKutu, sol, 36, 16, -3.7F, 7.5F, 2.3F, 3, 1, 3);     // alt kapak
		}
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		pestamal(govde, 92, 10, 7, 9);
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kol = ayna(CubeListBuilder.create(), sol, 0, 26, -3.5F, -2.5F, -2.5F, 5, 6, 5);  // şişkin pazı
			ayna(kol, sol, 20, 26, -3.5F, 6, -2.5F, 5, 5, 5);                                               // lastik eldiven
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kol, PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 40, 26, -2.5F, 9, -2.5F, 5, 3, 5), PartPose.ZERO);   // lastik çizme
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler deli_hekim.json → mcKlipSuresi) --------------------------------------------------------

	/**
	 * Testere atma (Q, 0,6 sn): testereyi başının arkasına kurar, sol el hedefe nişan alır, gövde geriye burulur (0,25);
	 * 0,38'de kolu öne savurup fırlatır (testere kolun uzantısı), gövde öne döner; toparlanma.
	 */
	public static final Klip TESTERE_ATMA = Klip.ozel("testere_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -168, 18, 22), kd(0.38F, -64, -12, 0), k(0.6F, -40, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, 30, 0, 0), kd(0.38F, -88, 0, 0), k(0.6F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -82, 10, -10), kd(0.38F, 16, 0, -12), k(0.6F, 10, 0, -10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -8, 18, 0), kd(0.38F, 12, -16, 0), k(0.6F, 8, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 0, -16, 0), k(0.38F, 4, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, 12, 0, 0), k(0.38F, -14, 0, 0), k(0.6F, -12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, -16, 0, 0), k(0.38F, 12, 0, 0), k(0.6F, 10, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Şok sarsılması (W, 0,8 sn): iki eli göğsüne vurur (0,18), 0,27'de elektrikle sarsılır: kollar yana fırlar, baş geriye
	 * düşer; 0,36'da toplanır, 0,45'te ikinci küçük sarsıntı; toparlanma.
	 */
	public static final Klip SOK_SARSILMA = Klip.ozel("sok_sarsilma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.18F, -62, -42, 0), kd(0.27F, -30, 0, 62), kd(0.36F, -58, -38, 0), kd(0.45F, -36, 0, 40), k(0.6F, -50, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.18F, -62, 42, 0), kd(0.27F, -30, 0, -62), kd(0.36F, -58, 38, 0), kd(0.45F, -36, 0, -40), k(0.6F, -50, 30, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.18F, 6, 0, 0), kd(0.27F, -12, 0, 4), kd(0.36F, 4, 0, -3), kd(0.45F, -8, 0, 2), k(0.6F, 2, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.18F, 10, 0, 0), kd(0.27F, -30, 0, 8), kd(0.36F, 6, 0, -6), kd(0.45F, -20, 0, 5), k(0.6F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Kemik sallama (E, 0,5 sn): testereyi sağ omzunun üstüne kaldırıp iki kez sallar, sol yumruk sıkılı, baş yana eğik. */
	public static final Klip KEMIK_SALLAMA = Klip.ozel("kemik_sallama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -132, 0, 28), k(0.4F, -120, 0, 34), k(0.55F, -134, 0, 28), k(0.7F, -122, 0, 32), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.25F, -30, 0, 0), k(0.7F, -30, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -30, 0, -26), k(0.7F, -28, 0, -24), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -6, 0, 14), k(0.7F, -4, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -5, 0, 0), k(0.7F, -4, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * İğne batırma (R, 1,0 sn): sol eli kaldırıp (0,15) 0,25'te göğsüne batırır, baş öne düşer; 0,45-0,85 kollarını yana açıp
	 * göğsünü şişirir, baş geride (doz etki ediyor); toparlanma.
	 */
	public static final Klip IGNE_BATIRMA = Klip.ozel("igne_batirma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -110, 0, -34), kd(0.25F, -62, 46, 0), k(0.38F, -60, 44, 0), k(0.5F, -18, 0, -66), k(0.85F, -16, 0, -64), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -12, 0, 10), k(0.5F, -18, 0, 62), k(0.85F, -16, 0, 60), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.5F, -60, 0, 0), k(0.85F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, 10, 0, 0), k(0.38F, 12, 0, 0), k(0.5F, -12, 0, 0), k(0.85F, -10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, 18, 0, 0), k(0.38F, 20, 0, 0), k(0.5F, -30, 0, 0), k(0.85F, -26, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 10), k(0.85F, 0, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.5F, 0, 0, -10), k(0.85F, 0, 0, -10), k(1, 0, 0, 0)))
			.build());
}
