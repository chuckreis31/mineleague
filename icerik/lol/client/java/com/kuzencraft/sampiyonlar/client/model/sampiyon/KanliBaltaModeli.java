package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.dirseklik;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.KanliBalta;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.YaratikParcalari;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Kanlı Balta: başı açık savaş lordu, kara zırh + dikenli omuzluk + kızıl pelerin, elde iki elle taşınan dev balta. Doku ve
 * balta {@code araclar/model/kanli_balta.py} (128x64 zırh, 64x64 balta), skin {@code araclar/skin/kanli_balta.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: kara omuzluk (tek lam) ve üstünde dört diken (bir büyük, üç küçük; omuzlukla birlikte kolun
 *       dönüşünün yarısını geri alır), kızıl armalı göğüs plakası, kemer + toka, zincir-plaka peştamal, geniş kızıl pelerin,
 *       dirseklik, yüzgeç dikenli bileklik, uyluk plakası + dizlik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#IKI_EL}: balta göğsün önünde çapraz, öbür el sapta.</li>
 *   <li><b>Klipler</b>: düz vuruş sırayla ağır çapraz / dikey / iki elle yatay savurma (ters savurmada balta yüzü kapatıyordu); Q {@link #KIYIM} (baltayı arkaya kurup 0,75 sn'de
 *       çevresinde tam tur savurur); W {@link #KAVRAMA} (baltayı omza kurar), güçlenen vuruşu ağır indirme ({@code ozel},
 *       sunucuda {@code KanliBalta.saldiriCarpani}); E {@link #CEKIS} (baltayı uzatıp 0,25 sn'de kancayla geri çeker);
 *       R gökten indirme (süresi {@code kanli_balta.json → mcKlipSuresi}: indirme anı 0,367 sn); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KanliBalta.class)
public final class KanliBaltaModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("kanli_balta");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_DIKEY, Klipler.CIFT_EL_SAVURMA);
		m.yuva(0, KIYIM).onizleme(0.4F, 0.66F, 0.74F);
		m.yuva(1, KAVRAMA).onizleme(0.3F, 0.55F, 0.85F);
		m.yuva(2, CEKIS).onizleme(0.3F, 0.4F, 0.6F);
		m.yuva(3, Klipler.GOKTEN_INDIRME).onizleme(0.14F, 0.27F, 0.6F); // indirme anı ~0,26
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(KanliBalta.ANIM_SAKAT, Klipler.AGIR_INDIRME);
	}

	/** Ek parçalar (doku yerleşimi kanli_balta.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 0, true), 0, 8, true), PartPose.ZERO);
		pelerin(govde, 0, 16, 10, 15);
		pestamal(govde, 28, 16, 6, 8);
		for (boolean sol : new boolean[] {false, true}) {
			CubeListBuilder kolKutu = dirseklik(CubeListBuilder.create(), sol, 44, 20);
			bileklik(kolKutu, sol, 64, 20);
			ayna(kolKutu, sol, 96, 0, -4.5F, 7, -1.5F, 1, 2, 3); // bilekliğin dış yanında yüzgeç diken
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolKutu, PartPose.ZERO);
			PartDefinition omuz = omuzluk(kol, sol, 44, 0, 1, false);
			// Omuzluk kubbesinin üstünde dikenler (sağ omuz koordinatı; z− öne, sağ omuzda dışa = −x)
			InsanParcalari.diken(omuz, "diken_buyuk", sol, BUYUK, -3.2F, -3.3F, 0, 0, -0.4F);
			InsanParcalari.diken(omuz, "diken_on", sol, KUCUK, -2.6F, -3.3F, -2.4F, 0.45F, -0.25F);
			InsanParcalari.diken(omuz, "diken_arka", sol, KUCUK, -2.6F, -3.3F, 2.4F, -0.45F, -0.25F);
			InsanParcalari.diken(omuz, "diken_dis", sol, KUCUK, -5.6F, -1.6F, 0, 0, -1.05F);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 84, 20), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Omuz dikenleri ({@link InsanParcalari#diken}): büyük taban 2x5 (72, 0) + uç 1x3 (80, 0); küçük 2x3 (84, 0) + 1x2 (92, 0). */
	private static final YaratikParcalari.Diken BUYUK = new YaratikParcalari.Diken(72, 0, 2, 5, 80, 0, 1, 3, -5 + 0.2F),
			KUCUK = new YaratikParcalari.Diken(84, 0, 2, 3, 92, 0, 1, 2, -3 + 0.2F);

	// --- Kendi klipleri (süreler kanli_balta.json → mcKlipSuresi) -------------------------------------------------------

	/**
	 * Kıyım (Q, 1,1 sn): baltayı iki elle sağ omzun arkasına kurar, gövde sağa burulur, dizler kırılır (0-0,55); sonra kollar
	 * yana açık, balta kolun uzantısı, bütün gövde bir tam tur döner (0,55-0,8): ağız 0,68'de (0,75 sn = gecikme) önden geçer.
	 */
	public static final Klip KIYIM = Klip.ozel("kiyim", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.35F, -150, 30, 40), k(0.54F, -156, 32, 46), k(0.6F, -18, 0, 84), k(0.8F, -16, 0, 84), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.35F, -128, -24, -12), k(0.54F, -132, -24, -14), k(0.6F, -12, 0, -55), k(0.8F, -10, 0, -55), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.35F, -30, 0, 0), k(0.54F, -34, 0, 0), k(0.6F, -82, 0, 0), k(0.8F, -82, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.35F, -5, 38, 0), kd(0.55F, -6, 48, 0), kd(0.8F, 6, -312, 0), k(1, 0, -360, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.4F, 0, -1.2F, 0), p(0.8F, 0, -1.5F, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.35F, 6, -20, 0), k(0.55F, 8, -24, 0), k(0.8F, 0, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.4F, -16, 0, 10), k(0.8F, -14, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.4F, 14, 0, -10), k(0.8F, 12, 0, -10), k(1, 0, 0, 0)))
			.build());

	/** Kavrama (W, 0,45 sn): baltayı iki elle sağ omzun üstüne kurar, baş öne eğik; sonraki vuruş ağır indirme. */
	public static final Klip KAVRAMA = Klip.ozel("kavrama", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.3F, -128, 22, 20), k(0.7F, -124, 22, 20), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.3F, -96, -28, -6), k(0.7F, -92, -28, -6), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.3F, 30, 0, 0), k(0.7F, 34, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.3F, 4, 18, 0), k(0.7F, 4, 16, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.3F, 10, -12, 0), k(0.7F, 10, -10, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Çekiş (E, 0,65 sn): baltayı kolu dümdüz öne uzatıp ağzı kanca gibi ileri savurur (0-0,3), 0,38'de (0,25 sn = gecikme)
	 * sertçe geri çeker, gövde geriye yaslanır; toparlanma.
	 */
	public static final Klip CEKIS = Klip.ozel("cekis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.28F, -100, -12, 0), kd(0.38F, -46, 28, 18), k(0.6F, -40, 26, 16), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.28F, 0, 0, -2.5F), pd(0.38F, 0, 0, 2), p(0.6F, 0, 0, 1.5F), p(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.28F, -30, 0, -24), k(0.38F, -60, 30, 0), k(0.6F, -54, 28, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.28F, -90, 0, 0), kd(0.38F, -28, 0, 0), k(0.6F, -24, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.28F, 14, 10, 0), kd(0.38F, -8, -16, 0), k(0.6F, -6, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.28F, -24, 0, 0), k(0.38F, 6, 0, 0), k(0.6F, 4, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.28F, 16, 0, 0), k(0.38F, -10, 0, 0), k(0.6F, -8, 0, 0), k(1, 0, 0, 0)))
			.build());
}
