package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.migfer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.tuy;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;

import com.kuzencraft.sampiyonlar.champion.champions.SancakPrensi;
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
 * Sancak Prensi: genç prens; mavi tüylü altın miğfer, gümüş zırh üstünde altın armalı mavi tabard, iri yuvarlak altın
 * omuzluklar, mavi pelerin, sol omzun üstünde dalgalanan sırt sancağı; elde kanatlı mızrak. Doku ve mızrak
 * {@code araclar/model/sancak_prensi.py} (128x64 zırh, 64x64 mızrak), skin {@code araclar/skin/sancak_prensi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: altın miğfer + mavi tüy, altın yanaklık, alında mavi taş; gümüş göğüs plakasının önünde
 *       kanatlı kalkan armalı tabard, tabard eteği ({@code etek}), dar mavi pelerin; iki lamlı altın omuzluk ve artı biçimli
 *       iki yuvarlatma katı; dirseklik, bileklik, uyluk plakası, dizlik. Sırtta sol kürekten yükselen direk, tepede dışa
 *       uzanan kol ve dışa dalgalanan mavi-altın bayrak ({@code sancak}).</li>
 *   <li><b>Biçim değiştiren yetenek</b>: E sancağı yere diker; dikili kaldığı sürece sırt sancağı gizlenir (sunucu
 *       görünüş bayrağı {@link SancakPrensi#BAYRAK_SANCAK}; model dosyasında {@code gizle("sancak", ...)}).</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ONDE_DIK}: mızrak önde dik (sancaklı mızrak).</li>
 *   <li><b>Klipler</b> (mızrağa uygun): düz vuruş sırayla saplama / {@link Klipler#MIZRAK_UST_SAPLAMA} / dikey indirme; Q {@link Klipler#MIZRAK_ATILIS}
 *       (geri çekip 0,4 sn'de uzun saplama); W göğe kaldırma (kalkan nidası); E {@link #SANCAK_ATMA} (sol elle sancağı
 *       ileri fırlatır); R gökten indirme (süresi {@code sancak_prensi.json → mcKlipSuresi}: iniş 0,35 sn); geri çağırma
 *       diz çökme.</li>
 * </ul>
 */
@ModelSahibi(SancakPrensi.class)
public final class SancakPrensiModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare).gizle("sancak", SancakPrensi.BAYRAK_SANCAK);
		m.insanPozu(TasimaPozu.ONDE_DIK);
		m.silah("sancak_prensi");
		m.duzVurus(Klipler.SAPLAMA).sirayla(Klipler.MIZRAK_UST_SAPLAMA, Klipler.AGIR_DIKEY);
		m.yuva(0, Klipler.MIZRAK_ATILIS).onizleme(0.3F, 0.57F, 0.75F);
		m.yuva(1, Klipler.GOGE_KALDIRMA);
		m.yuva(2, SANCAK_ATMA).onizleme(0.12F, 0.3F, 0.55F);
		m.yuva(3, Klipler.GOKTEN_INDIRME).onizleme(0.14F, 0.27F, 0.6F); // iniş anı ~0,26
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi sancak_prensi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		CubeListBuilder kafaKutu = migfer(CubeListBuilder.create(), 0, 0)
				.texOffs(82, 0).addBox(-1, -8.5F, -5.5F, 2, 2, 1);         // alında mavi taş
		ayna(kafaKutu, false, 72, 0, -5, -6.5F, -4, 1, 5, 4);               // yanaklıklar
		ayna(kafaKutu, true, 72, 0, -5, -6.5F, -4, 1, 5, 4);
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		tuy(kafa, 60, 0);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 23, false), 28, 23, false)
				.texOffs(56, 23).addBox(-3, 0, -3.5F, 6, 8, 1), PartPose.ZERO);   // tabard (göğüs plakasının önünde)
		pestamal(govde, 16, 31, 6, 9);                                       // tabard eteği
		pelerin(govde, 0, 31, 7, 14);
		// Sırt sancağı: sol kürek kemiğinden yükselen direk (tepe arkaya ve dışa yatık; pelerinin ve kolun dışında), tepede
		// altın topuz, dışa uzanan kol ve ondan dışa doğru dalgalanan bayrak (direk menteşesinde savrulur)
		InsanParcalari.sirtSancagi(govde, 30, 31, PartPose.offsetAndRotation(3.4F, 3, 4.0F, -0.12F, 0, 0.1F));
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 88, 0), PartPose.ZERO);
			omuzluk(kol, sol, 70, 31, 2, false, true);                         // iri yuvarlak (artı biçimli iki kat)
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 88, 8), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler sancak_prensi.json → mcKlipSuresi; düz vuruşta saldırı aralığından) -------------------

	/**
	 * Sancak atma (E, 0,5 sn): sol kol hızla geriye-yukarı kurulur (0-0,12), 0,2'de ileri-yukarı fırlatır (sancak uçar);
	 * mızrak sağ elde yana açılır, gövde sola burulur; toparlanma.
	 */
	public static final Klip SANCAK_ATMA = Klip.ozel("sancak_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, -150, 0, 20), kd(0.22F, -110, 0, -6), k(0.5F, -96, 0, -8), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -10, 0, 22), k(0.5F, -14, 0, 26), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, 14, 0, 0), k(0.5F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, -6, -22, 0), kd(0.22F, 8, 18, 0), k(0.5F, 6, 14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.12F, -10, 10, 0), k(0.3F, -12, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.22F, -22, 0, 0), k(0.5F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.22F, 14, 0, 0), k(0.5F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());
}
