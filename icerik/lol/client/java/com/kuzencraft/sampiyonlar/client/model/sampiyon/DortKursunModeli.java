package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bileklik;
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

import com.kuzencraft.sampiyonlar.champion.champions.DortKursun;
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
 * Dört Kurşun: sahne maskeli, gösteriye düşkün tetikçi; yüzün alt yarısında krem sahne maskesi (bir yanı gülen), taranmış
 * koyu kızıl saç, altın kenarlı bordo ceket, krem dik yaka, göğüste kırmızı çiçek iğnesi; sol omuzda tek altın omuzluk,
 * önde iki parçalı ceket eteği, arkada yarık uzun ceket kuyruğu; elde uzun namlulu, dört kurşunluk altın işlemeli tabanca.
 * Doku ve tabanca {@code araclar/model/dort_kursun.py} (128x64 ek parça, 64x64 tabanca), skin {@code araclar/skin/dort_kursun.py}.
 * <ul>
 *   <li><b>Taşıma</b> {@link TasimaPozu#YAN_TEK_EL}: tabanca sağ yanda, sol el serbest (klipte arkasında).</li>
 *   <li><b>Klipler</b>: düz vuruş {@link #TEK_ATIS} (yan duruş, sol el arkada); 4. kurşun {@code ozel(0)} →
 *       {@link #DORDUNCU_ATIS} (tabancayı başının yanına kaldırıp indirerek ağır atış; sunucuda {@code DortKursun.ANIM_DORDUNCU});
 *       şarjör dolumu {@code ozel(1)} → {@link #DOLUM} (namlu yukarıda, sol el dört kez kurşun sürer; süre sunucudan);
 *       Q {@link #FISEK_ATMA} (sol elle fırlatma); W {@link #UZAK_NISAN} (iki elle uzun nişan, 0,75 sn'de atış); E
 *       {@link #KAPAN_ATMA} (sol elle yere bırakma); R {@link #FINAL_DURUSU} (döngülü, kanal boyunca açık duruşta iki elle
 *       nişan) ve her kurşunda {@code ozel(2)} → {@link #FINAL_ATISI} (bir tur geri tepme, sonra sunucu duruşa döndürür);
 *       geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(DortKursun.class)
public final class DortKursunModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.YAN_TEK_EL);
		m.silah("dort_kursun");
		m.duzVurus(TEK_ATIS).onizleme(0.14F, 0.3F, 0.5F);
		m.ozel(DortKursun.ANIM_DORDUNCU, DORDUNCU_ATIS).onizleme(0.16F, 0.37F, 0.6F);
		m.ozel(DortKursun.ANIM_DOLUM, DOLUM).onizleme(0.2F, 0.5F, 0.9F);
		m.yuva(0, FISEK_ATMA).onizleme(0.2F, 0.36F, 0.6F);
		m.yuva(1, UZAK_NISAN).onizleme(0.3F, 0.69F, 0.85F);   // atış 0,75 sn (1,1 sn'lik klipte 0,68)
		m.yuva(2, KAPAN_ATMA).onizleme(0.2F, 0.4F, 0.7F);
		m.yuva(3, FINAL_DURUSU).toplam("sure").onizleme(0.1F, 0.5F, 0.9F);
		m.ozel(DortKursun.ANIM_FINAL_ATIS, FINAL_ATISI).onizleme(0.02F, 0.1F, 0.5F);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi dort_kursun.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: yüzün alt yarısında sahne maskesi (yüzden 0,8 önde), üstte taranmış saç kabuğu
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -4.5F, -5.2F, 9, 5, 1)        // maske
				.texOffs(24, 0).addBox(-4.5F, -8.6F, -4.5F, 9, 2, 9),       // saç kabuğu
				PartPose.ZERO);
		// Gövde: krem dik yaka (önü açık), kemer + toka, göğüste çiçek iğnesi, önde etek, arkada yarık ceket kuyruğu
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(CubeListBuilder.create()
				.texOffs(0, 12).addBox(-5, -2.5F, -3, 10, 3, 6)            // dik yaka
				.texOffs(62, 0).addBox(1.2F, 1.5F, -3, 2, 2, 1), 0, 22, true), PartPose.ZERO);   // çiçek iğnesi (sol göğüs)
		pestamal(govde, 36, 22, 8, 7);
		pelerin(govde, 56, 22, 9, 15);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", bileklik(CubeListBuilder.create(), sol, 0, 32), PartPose.ZERO);
			if (sol) omuzluk(kol, true, 80, 0, 1, false);             // tek altın omuzluk (sol)
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak",
					ayna(CubeListBuilder.create(), sol, 24, 32, -2.5F, 6, -2.5F, 5, 2, 5), PartPose.ZERO);   // çizme ağzı
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	// --- Kendi klipleri (süreler dort_kursun.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ----------------------
	// Ana el: kol −72 + taban −18 = −90 (öne yatay), silah −88 = namlu kolun uzantısı. Namlu doğrultusu (0 aşağı, 90 öne,
	// 180 yukarı) = kolun toplam açısı + 90 + silah: namlu dik yukarı için silah = 90 − kolun toplam açısı.

	/** Tek atış (düz vuruş): yan duruş, sağ kol öne, sol el belin arkasında; 0,24'te geri tepme. */
	public static final Klip TEK_ATIS = Klip.ozel("tek_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, -72, -6, 0), kd(0.22F, -72, -6, 0), k(0.3F, -90, -6, 0), k(0.5F, -72, -6, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.14F, -88, 0, 0), k(0.6F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, 24, -20, -12), k(0.6F, 24, -20, -12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, -16, 0), k(0.6F, 0, -16, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, 14, 0), k(0.6F, 0, 14, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dördüncü atış (4. kurşun): tabancayı namlu yukarıda başının yanına kaldırır (0,16), indirip iki elle nişan alır,
	 * 0,36'da ağır geri tepme (kollar kalkar, gövde geri yaslanır), toparlanma.
	 */
	public static final Klip DORDUNCU_ATIS = Klip.ozel("dorduncu_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.16F, -132, -10, 8), k(0.3F, -72, -10, 0), kd(0.34F, -72, -10, 0), kd(0.4F, -112, -10, 0), k(0.62F, -74, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.16F, -30, 0, 0), k(0.3F, -88, 0, 0), k(0.7F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.16F, 10, 0, -10), k(0.3F, -70, 34, 0), kd(0.34F, -70, 34, 0), kd(0.4F, -100, 34, 0), k(0.62F, -70, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.16F, -4, -8, 0), k(0.3F, 2, -12, 0), kd(0.34F, 2, -12, 0), kd(0.4F, -10, -12, 0), k(0.65F, 0, -10, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.34F, 0, 0, 0), pd(0.4F, 0, 0, 2), p(0.65F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.16F, -6, 8, 0), k(0.3F, 6, 10, 0), k(0.7F, 6, 10, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dolum (şarjör boşalınca; süre sunucudan): namlu dik yukarıda göğsün önünde, sol el dört kez kurşun sürer (0,2 / 0,38 /
	 * 0,56 / 0,74), sonunda tabancayı öne çevirip hazır duruşa iner.
	 */
	public static final Klip DOLUM = Klip.ozel("dolum", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, -34, 6, 12), k(0.82F, -34, 6, 12), k(0.92F, -60, 0, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.1F, 40, 0, 0), k(0.82F, 40, 0, 0), k(0.92F, -80, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -56, 18, 0),
					k(0.16F, -50, 14, 0), k(0.2F, -60, 20, 0), k(0.34F, -50, 14, 0), k(0.38F, -60, 20, 0),
					k(0.52F, -50, 14, 0), k(0.56F, -60, 20, 0), k(0.7F, -50, 14, 0), k(0.74F, -60, 20, 0),
					k(0.84F, -40, 20, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 22, -14, 0), k(0.82F, 22, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 4, 6, 0), k(0.82F, 4, 6, 0), k(1, 0, 0, 0)))
			.build());

	/** Fişek atma (Q, 0,25 sn): tabanca yanda, sol kol geriye kurup 0,36'da önden fırlatır. */
	public static final Klip FISEK_ATMA = Klip.ozel("fisek_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 36, 0, -16), kd(0.28F, 20, 0, -14), k(0.36F, -104, 12, 0), k(0.6F, -80, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 10, 0, 14), k(0.6F, 6, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, -2, -18, 0), k(0.36F, 6, 16, 0), k(0.65F, 2, 10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 0, 16, 0), k(0.36F, 0, -12, 0), k(0.65F, 0, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.36F, -16, 0, 0), k(0.65F, -12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/** Uzak nişan (W, 1,1 sn): iki elle uzun nişan, ayaklar açık, 0,68'de (0,75 sn) atış ve geri tepme. */
	public static final Klip UZAK_NISAN = Klip.ozel("uzak_nisan", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.15F, -74, -4, 0), k(0.4F, -73, -4, 0), kd(0.68F, -74, -4, 0), kd(0.73F, -100, -4, 0), k(0.88F, -74, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), p(0.68F, 0, 0, 0), pd(0.73F, 0, 0, 2), p(0.88F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, 0, 0, 0), k(0.15F, -88, 0, 0), k(0.9F, -88, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.15F, -74, 34, 0), k(0.4F, -73, 34, 0), kd(0.68F, -74, 34, 0), kd(0.73F, -98, 34, 0), k(0.88F, -74, 34, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.15F, 2, -12, 0), kd(0.68F, 2, -12, 0), kd(0.73F, -6, -12, 0), k(0.9F, 0, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.15F, 6, -8, 0), k(0.9F, 6, -8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.15F, 10, 0, 8), k(0.9F, 10, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.15F, -12, 0, -8), k(0.9F, -12, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Kapan atma (E): hafif eğilip sol elle çiçeği önüne, aşağı doğru bırakır (0,4); tabanca yanda. */
	public static final Klip KAPAN_ATMA = Klip.ozel("kapan_atma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, 26, 0, -12), k(0.4F, -62, 6, -4), k(0.65F, -50, 4, -4), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, 8, 0, 12), k(0.65F, 6, 0, 10), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 4, -10, 0), k(0.4F, 14, 8, 0), k(0.7F, 8, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.4F, 16, -6, 0), k(0.7F, 12, -4, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.4F, -18, 0, 0), k(0.7F, -14, 0, 0), k(1, 0, 0, 0)))
			.build());

	// R: duruş ve atış aynı pozu paylaşır (atış klibi bittiğinde sunucu duruşu kalan kanalla yeniden başlatır).
	private static final float F_SAG = -74, F_SOL = -84;

	/** Final duruşu (R, döngülü: kanal boyunca): açık duruş, tabanca iki elle göz hizasında, hafif nefes. */
	public static final Klip FINAL_DURUSU = Klip.ozel("final_durusu", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("sag_kol", don(k(0, F_SAG, -4, 0), k(0.5F, F_SAG + 1.5F, -4, 0), k(1, F_SAG, -4, 0)))
			.addAnimation(Klip.SILAH, don(k(0, -88, 0, 0), k(1, -88, 0, 0)))
			.addAnimation("sol_kol", don(k(0, F_SOL, 38, 0), k(0.5F, F_SOL + 1.5F, 38, 0), k(1, F_SOL, 38, 0)))
			.addAnimation(Klip.KOK, don(k(0, 3, -12, 0), k(0.5F, 2, -12, 0), k(1, 3, -12, 0)))
			.addAnimation("kafa", don(k(0, 8, -8, 0), k(1, 8, -8, 0)))
			.addAnimation("sag_bacak", don(k(0, 12, 0, 8), k(1, 12, 0, 8)))
			.addAnimation("sol_bacak", don(k(0, -14, 0, -8), k(1, -14, 0, -8)))
			.build());

	/** Final atışı (R'nin her kurşunu; bir tur): duruştan başlar, 0,08'de sert geri tepme, 0,4'te duruşa döner. */
	public static final Klip FINAL_ATISI = Klip.ozel("final_atisi", AnimationDefinition.Builder.withLength(1).looping()
			.addAnimation("sag_kol", don(k(0, F_SAG, -4, 0), kd(0.08F, F_SAG - 24, -4, 0), k(0.4F, F_SAG, -4, 0), k(1, F_SAG, -4, 0)))
			.addAnimation("sag_kol", tasi(p(0, 0, 0, 0), pd(0.08F, 0, 0, 2.5F), p(0.4F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.SILAH, don(k(0, -88, 0, 0), k(1, -88, 0, 0)))
			.addAnimation("sol_kol", don(k(0, F_SOL, 38, 0), kd(0.08F, F_SOL - 22, 38, 0), k(0.4F, F_SOL, 38, 0), k(1, F_SOL, 38, 0)))
			.addAnimation(Klip.KOK, don(k(0, 3, -12, 0), kd(0.08F, -8, -12, 0), k(0.45F, 3, -12, 0), k(1, 3, -12, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), pd(0.08F, 0, 0, 1.5F), p(0.45F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 8, -8, 0), kd(0.08F, 0, -8, 0), k(0.45F, 8, -8, 0), k(1, 8, -8, 0)))
			.addAnimation("sag_bacak", don(k(0, 12, 0, 8), k(1, 12, 0, 8)))
			.addAnimation("sol_bacak", don(k(0, -14, 0, -8), k(1, -14, 0, -8)))
			.build());
}
