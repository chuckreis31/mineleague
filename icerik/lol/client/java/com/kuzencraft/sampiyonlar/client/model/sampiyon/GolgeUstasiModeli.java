package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.GolgeUstasi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Gölge Ustası: kapüşonlu kara giysili gölge savaşçısı; yüzünü örten kızıl göz yarıklı metal siper (alında sırt, iki yanda
 * kanat gibi geriye açılan uçlar), kat kat sivri omuz plakaları, göğüste kızıl V'li kara plaka, yırtık kenarlı kısa kara
 * pelerin, kızıl kemer; iki önkolda kolun boyunca uzanıp yumruğun ötesinde öne kıvrılan çelik bıçaklar. Elde silah yok.
 * Doku {@code araclar/model/golge_ustasi.py} (128x64), skin {@code araclar/skin/golge_ustasi.py}.
 * <ul>
 *   <li><b>Gölge kopyaları</b> ({@code champion/Golgeler}, W / R) ayrı efekttir (kara siluet): model onları değiştirmez.</li>
 *   <li><b>Klipler</b> (silahsız, önkol bıçaklarıyla): düz vuruş sırayla {@link #SAG_BICAK} / {@link #SOL_BICAK} /
 *       {@link #CIFT_SAPLAMA}; Q {@link #YILDIZ_ATMA}; W {@link #GOLGE_GONDERME}; E {@link #DONUS_KESIS}; R
 *       {@link #ARKADAN_INIS}; geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(GolgeUstasi.class)
public final class GolgeUstasiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.duzVurus(SAG_BICAK).sirayla(SOL_BICAK, CIFT_SAPLAMA);
		m.yuva(0, YILDIZ_ATMA).onizleme(0.15F, 0.3F, 0.55F);
		m.yuva(1, GOLGE_GONDERME).onizleme(0.15F, 0.3F, 0.6F);
		m.yuva(2, DONUS_KESIS).onizleme(0.1F, 0.22F, 0.4F);
		m.yuva(3, ARKADAN_INIS).onizleme(0.2F, 0.5F, 0.62F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi golge_ustasi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kapüşon (önü açık: ön yüzün yalnız kenarı boyalı), arkada sarkan uç; metal siper, alın sırtı, yanlarda geriye uçlar
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 9, 9, new CubeDeformation(0.1F))   // kapüşon
				.texOffs(36, 0).addBox(-4, -6.2F, -4.75F, 8, 6, 1)                 // yüz siperi
				.texOffs(54, 0).addBox(-0.5F, -7.6F, -5.4F, 1, 7, 1)               // alından çeneye sırt
				.texOffs(58, 0).addBox(-1.5F, -11.2F, 3, 3, 3, 3);                 // kapüşonun sarkan ucu
		ayna(kafaKutu, false, 70, 0, -5.3F, -5.6F, -3.8F, 1, 2, 5);           // siperin kulak üstünde geriye açılan uçları
		ayna(kafaKutu, true, 84, 0, -5.3F, -5.6F, -3.8F, 1, 2, 5);
		kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 20, false), 0, 28, true), PartPose.ZERO);
		pelerin(govde, 40, 20, 8, 12);
		for (boolean sol : new boolean[] {false, true}) {
			// Önkol: bıçak kılıfı (kolu saran plaka), dış yanda kolun boyunca bıçak, yumruğun ötesinde öne kıvrılan uç
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol",
					ayna(CubeListBuilder.create(), sol, 60, 20, -3.5F, 3.5F, -2.5F, 5, 5, 5), PartPose.ZERO);
			omuzluk(kol, sol, 80, 20, 2, true);
			PartDefinition bicak = kol.addOrReplaceChild("bicak", ayna(CubeListBuilder.create(), sol, 60, 32, -0.5F, 0, -1, 1, 9, 2),
					PartPose.offsetAndRotation(sol ? 3.6F : -3.6F, 3, 0, 0, 0, sol ? -0.08F : 0.08F));
			bicak.addOrReplaceChild("bicak_uc", ayna(CubeListBuilder.create(), sol, 68, 32, -0.5F, 0, -0.5F, 1, 5, 1),
					PartPose.offsetAndRotation(0, 8.8F, -0.6F, -0.45F, 0, 0));
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler golge_ustasi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------
	// Silah yok: bıçaklar önkolda; kol kalkınca bıçak kolun uzantısı olur.

	/** Sağ bıçak (düz vuruş): sağ kol dışarıdan yukarı kalkar, önkol bıçağı çapraz aşağı iner (0,28). */
	public static final Klip SAG_BICAK = Klip.ozel("sag_bicak", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -130, 20, 40), kd(0.28F, -60, -44, -6), k(0.5F, -50, -36, -4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -50, 0, -10), k(0.28F, 6, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, -2, -18, 0), kd(0.3F, 6, 20, 0), k(1, 0, 0, 0)))
			.build());

	/** Sol bıçak (düz vuruş): {@link #SAG_BICAK}'ın sol kolla aynası (0,28). */
	public static final Klip SOL_BICAK = Klip.ozel("sol_bicak", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -130, -20, -40), kd(0.28F, -60, 44, 6), k(0.5F, -50, 36, 4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -32, 0, 10), k(0.28F, 6, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, -2, 18, 0), kd(0.3F, 6, -20, 0), k(1, 0, 0, 0)))
			.build());

	/** Çift saplama (düz vuruş): iki kol bele çekilir, iki bıçak birlikte öne saplanır (0,3), gövde öne atılır. */
	public static final Klip CIFT_SAPLAMA = Klip.ozel("cift_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, 14), kd(0.3F, -88, -14, 0), k(0.5F, -84, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, 30, 0, -14), kd(0.3F, -88, 14, 0), k(0.5F, -84, 12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, -6, 0, 0), kd(0.3F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.3F, 0, -0.5F, -2), p(0.6F, 0, -0.5F, -1.5F), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.3F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.3F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Yıldız atma (Q, 0,4 sn): sağ el sol omza çekilir, yatay savrulup bıçak yıldızı bırakır (0,3), kol hedefte. */
	public static final Klip YILDIZ_ATMA = Klip.ozel("yildiz_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -100, -70, 0), kd(0.3F, -92, 26, 4), k(0.55F, -88, 22, 4), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -30, 0, -14), k(0.3F, 20, 0, -18), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 0, 28, 0), kd(0.3F, 4, -14, 0), k(0.6F, 2, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 0, -20, 0), k(0.3F, 0, 8, 0), k(1, 0, 0, 0)))
			.build());

	/** Gölge gönderme (W, 0,45 sn): sağ kol öne uzanır, açık avuç hedefe (0,25), sol kol geride, gövde öne yaslanır. */
	public static final Klip GOLGE_GONDERME = Klip.ozel("golge_gonderme", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -40, -30, 20), kd(0.25F, -96, 4, 0), k(0.6F, -92, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, 36, 0, -14), k(0.6F, 32, 0, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -4, -12, 0), kd(0.25F, 10, 8, 0), k(0.6F, 8, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.25F, -20, 0, 0), k(0.6F, -18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.25F, 14, 0, 0), k(0.6F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Dönüş kesişi (E, 0,4 sn): iki kol yana açık (bıçaklar dışa), çömelip tek hızlı tur (0,05-0,3). */
	public static final Klip DONUS_KESIS = Klip.ozel("donus_kesis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.05F, -20, 0, 84), k(0.32F, -20, 0, 84), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.05F, -20, 0, -84), k(0.32F, -20, 0, -84), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), kd(0.05F, 10, 0, 0), kd(0.3F, 10, -360, 0), k(0.5F, 0, -360, 0), k(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.05F, 0, -2.5F, 0), p(0.32F, 0, -2.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.05F, -30, 0, 16), k(0.32F, -30, 0, 16), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.05F, 24, 0, -16), k(0.32F, 24, 0, -16), k(1, 0, 0, 0)))
			.build());

	/**
	 * Arkadan iniş (R, 0,75 sn): yere çöker, kollar geride (0-0,3; hedef alınamaz atılış), hedefin arkasında belirip iki
	 * bıçağı yukarıdan çapraz indirir (0,5), doğrulur.
	 */
	public static final Klip ARKADAN_INIS = Klip.ozel("arkadan_inis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -4, 0), p(0.4F, 0, 2, 0), kd(0.5F, 0, -2, 0), p(0.7F, 0, -1, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 30, 0, 0), k(0.4F, -6, 0, 0), kd(0.5F, 20, 0, 0), k(0.7F, 12, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 50, 0, 30), k(0.4F, -170, 10, 20), kd(0.5F, -50, -40, 0), k(0.7F, -40, -30, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 50, 0, -30), k(0.4F, -170, -10, -20), kd(0.5F, -50, 40, 0), k(0.7F, -40, 30, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, -20, 0, 0), k(0.5F, 10, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, -50, 0, 10), k(0.4F, -20, 0, 0), k(0.5F, -40, 0, 10), k(0.7F, -24, 0, 6), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, 40, 0, -10), k(0.4F, 10, 0, 0), k(0.5F, 30, 0, -10), k(0.7F, 16, 0, -6), k(1, 0, 0, 0)))
			.build());
}
