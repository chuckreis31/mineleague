package com.kuzencraft.sampiyonlar.client.model.sampiyon;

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
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.HilalMizrak;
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
 * Hilal Mızrak: kır sakallı yaşlı komutan; kızıl lake miğfer, gümüş zırh, kızıl pelerin, elde hilal ağızlı mızrak. Doku ve
 * mızrak {@code araclar/model/hilal_mizrak.py} (128x64 zırh, 64x64 mızrak), skin {@code araclar/skin/hilal_mizrak.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kızıl miğfer + altın sorguç + arkaya akan kızıl at kılı püskül ({@code tuy}: yürüyüşle savrulur),
 *       dışa açık ense siperi, 3B kır sakal; altın hilal armalı gümüş göğüs plakası, kemer + toka, kızıl peştamal, uzun kızıl
 *       pelerin; iki lamlı gümüş omuzluk (kanatsız), dirseklik, bileklik, kızıl lake uyluk plakası, dizlik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: mızrak sağ yanda dik, yürüme sopası gibi (önde dik tutuş yüzü kapatıyordu;
 *       Sancak Prensi'nin önde dik sancaklı mızrağından da ayrılır).</li>
 *   <li><b>Klipler</b> (mızrağa uygun: saplama, kesme, iki elle itme; yatay kılıç savurması yok): düz vuruş sırayla saplama /
 *       {@link Klipler#MIZRAK_KESME} / {@link Klipler#MIZRAK_IKI_EL_SAPLAMA}; Q {@link Klipler#MIZRAK_HAZIR_DURUS} (mızrak önde yatay, diz kırık), Q'nun 3. vuruşu
 *       {@link Klipler#MIZRAK_YUKARI_SAVURMA} (hedefi havaya kaldıran alttan savurma; {@code ozel}, sunucuda {@code HilalMizrak.saldiriIsabet});
 *       W {@link #YELPAZE_SAPLAMA} (önde dört yelpaze kesik, 0,5 sn'de uzun saplama); E {@link #HUCUM} (mızrak önde hücum, varışta
 *       yukarıdan indirme); R {@link Klipler#DONEREK_SUPURME} (mızrağı sağa kurup 0,35 sn'de çevresinde tam tur süpürme); geri
 *       çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(HilalMizrak.class)
public final class HilalMizrakModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("hilal_mizrak");
		m.duzVurus(Klipler.SAPLAMA).sirayla(Klipler.MIZRAK_KESME, Klipler.MIZRAK_IKI_EL_SAPLAMA);
		m.yuva(0, Klipler.MIZRAK_HAZIR_DURUS);
		m.yuva(1, YELPAZE_SAPLAMA).onizleme(0.18F, 0.5F, 0.64F);
		m.yuva(2, HUCUM).onizleme(0.25F, 0.4F, 0.5F);
		m.yuva(3, Klipler.DONEREK_SUPURME).onizleme(0.3F, 0.42F, 0.6F);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(HilalMizrak.ANIM_UCUNCU, Klipler.MIZRAK_YUKARI_SAVURMA).onizleme(0.15F, 0.3F, 0.55F);
	}

	/** Ek parçalar (doku yerleşimi hilal_mizrak.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", migfer(CubeListBuilder.create(), 0, 0)
				.texOffs(72, 0).addBox(-0.5F, -14, -1.5F, 1, 3, 1)       // altın sorguç çubuğu (püskülün önünde)
				.texOffs(96, 0).addBox(-3, -3, -4.6F, 6, 5, 1), PartPose.ZERO); // kır sakal
		tuy(kafa, 60, 0);                                                  // kızıl at kılı püskül
		kafa.addOrReplaceChild("ense", CubeListBuilder.create().texOffs(76, 0).addBox(-4.5F, 0, -0.5F, 9, 4, 1),
				PartPose.offsetAndRotation(0, -6.6F, 4.6F, 0.28F, 0, 0)); // dışa açık ense siperi
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 23, true), 28, 23, true), PartPose.ZERO);
		pestamal(govde, 22, 31, 6, 8);
		pelerin(govde, 0, 31, 10, 16);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 64, 23), PartPose.ZERO);
			omuzluk(kol, sol, 36, 31, 2, false);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 110, 0), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler hilal_mizrak.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ---------------------

	/**
	 * Yelpaze saplama (W, 0,8 sn): mızrağı önde sağa-sola dört kez savurur (yelpaze kesikler, 0,05-0,4), geri çeker ve 0,62'de
	 * (0,5 sn = gecikme) öne adımla uzun saplama; toparlanma.
	 */
	public static final Klip YELPAZE_SAPLAMA = Klip.ozel("yelpaze_saplama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.07F, -78, 38, 18), kd(0.16F, -74, -44, 0), kd(0.25F, -78, 38, 16), kd(0.35F, -74, -40, 0),
					k(0.5F, -40, 28, 14), kd(0.62F, -92, -6, 0), k(0.8F, -88, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.35F, 0, 0, 0), p(0.5F, 0, 0, 2.5F), pd(0.62F, 0, 0, -3.5F), p(0.8F, 0, 0, -3), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -30, 0, -20), k(0.5F, -36, 0, -18), k(0.62F, 10, 0, -26), k(0.8F, 8, 0, -24), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.07F, -78, 0, 0), k(0.35F, -78, 0, 0), k(0.5F, -60, 0, 0), k(0.62F, -88, 0, 0), k(0.8F, -86, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.07F, 0, 18, 0), k(0.16F, 0, -18, 0), k(0.25F, 0, 18, 0), k(0.35F, 0, -16, 0),
					k(0.5F, -4, 16, 0), kd(0.62F, 12, -6, 0), k(0.8F, 10, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.62F, -30, 0, 0), k(0.8F, -28, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.5F, 0, 0, 0), k(0.62F, 20, 0, 0), k(0.8F, 18, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Hücum (E, 0,6 sn): mızrak önde yatay, gövde öne eğik koşu (0-0,3), varışta başın üstünden yere indirme (0,4). */
	public static final Klip HUCUM = Klip.ozel("hucum", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.12F, -82, -8, 0), k(0.3F, -84, -8, 0), k(0.35F, -158, -10, 0), kd(0.42F, -44, -20, 0), k(0.65F, -40, -18, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.12F, 20, 0, -14), k(0.3F, 24, 0, -14), k(0.35F, -150, 10, 0), k(0.42F, -54, 28, 0), k(0.65F, -50, 26, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.12F, -88, 0, 0), k(0.3F, -88, 0, 0), k(0.35F, -88, 0, 0), k(0.42F, -80, 0, 0), k(0.65F, -78, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.12F, 18, 0, 0), k(0.3F, 18, 0, 0), k(0.35F, -6, 0, 0), kd(0.42F, 22, 0, 0), k(0.65F, 18, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.12F, -34, 0, 0), k(0.3F, 26, 0, 0), k(0.42F, -26, 0, 0), k(0.65F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.12F, 28, 0, 0), k(0.3F, -30, 0, 0), k(0.42F, 18, 0, 0), k(0.65F, 16, 0, 0), k(1, 0, 0, 0)))
			.build());
}
