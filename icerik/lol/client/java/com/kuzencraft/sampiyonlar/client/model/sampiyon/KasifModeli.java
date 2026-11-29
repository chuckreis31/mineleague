package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.ayna;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.don;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.k;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.kd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.p;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.pd;
import static com.kuzencraft.sampiyonlar.client.model.anim.Klip.tasi;

import com.kuzencraft.sampiyonlar.champion.champions.Kasif;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Kaşif: geriye taranmış dikenli sarı saçlı, saçının üstünde pirinç çerçeveli yuvarlak gözlüklü, mavi ceketli, beyaz
 * gömlekli, kahve kemerli genç maceracı; elinde silah yok, ana elinin karşısındaki kolunda parlak altın büyü eldiveni.
 * Doku {@code araclar/model/kasif.py} (128x64), skin {@code araclar/skin/kasif.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: saç kabuğu + geriye yatık sekiz diken, saçın üstünde iki yuvarlak camlı gözlük (bant), dik
 *       ceket yakası, önde ceketin açık kenarları, arkada yarık ceket kuyruğu ({@code pelerin} adıyla), kemer + toka + sağ
 *       kalçada çanta; eldiven ({@code eldiven}: önkol kabuğu, parmak plakası, dış yanda sırt ve mavi taş).</li>
 *   <li><b>Eldiven</b> iki kolda da tanımlı; {@link #herKare} ana eldekini gizler (sağ elli oyuncuda sol kolda görünür, sol
 *       elli oyuncuda klipler aynalandığı için sağ kolda).</li>
 *   <li><b>Klipler</b> (eldivenli kol = sol kol, sol elli oyuncuda ayna): düz vuruş sırayla {@link #ELDIVEN_ATISI} /
 *       {@link #YANDAN_ATIS}; Q {@link #UZUN_ATIS} (öbür el bileği kavrar, 0,25 sn'de atış); W {@link #KURE_FIRLATMA}
 *       (baş üstünden fırlatma); E {@link #ISINLANIP_ATIS} (çömelik iniş, eldivenle hedefi gösterir); R {@link #DEV_DALGA}
 *       (iki el geride yüklenir, 1 sn'de öne itiş, geri kayma); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(Kasif.class)
public final class KasifModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), KasifModeli::herKare);
		m.duzVurus(ELDIVEN_ATISI).sirayla(YANDAN_ATIS).onizleme(0.14F, 0.22F, 0.5F);
		m.yuva(0, UZUN_ATIS).onizleme(0.25F, 0.47F, 0.65F);     // atış 0,25 sn
		m.yuva(1, KURE_FIRLATMA).onizleme(0.2F, 0.45F, 0.7F);   // fırlatma 0,25 sn
		m.yuva(2, ISINLANIP_ATIS).onizleme(0.1F, 0.4F, 0.65F);
		m.yuva(3, DEV_DALGA).onizleme(0.35F, 0.78F, 0.9F);      // atış 1 sn (1,3 sn'lik klipte 0,77)
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ortak canlanma + eldiven yalnız ana elin karşısındaki kolda (kliplerin oynattığı kol). */
	static void herKare(ModelPart kok, AvatarRenderState s) {
		InsanParcalari.herKare(kok, s);
		boolean sagEl = s.mainArm == HumanoidArm.RIGHT;
		kok.getChild("sag_kol").getChild("eldiven").visible = !sagEl;
		kok.getChild("sol_kol").getChild("eldiven").visible = sagEl;
	}

	/** Ek parçalar (doku yerleşimi kasif.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		// Kafa: saç kabuğu, saçın üstünde gözlük bandı + iki yuvarlak cam (artı biçimli iki kutu); geriye yatık dikenler
		CubeListBuilder kafaKutu = CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -9.4F, -4.5F, 9, 3, 9)
				.texOffs(36, 0).addBox(-5, -8.6F, -5, 10, 1, 10);
		for (boolean sol : new boolean[] {false, true}) {
			ayna(kafaKutu, sol, 76, 0, -3.9F, -10.6F, -6, 3, 2, 1);          // camın yatay kolu
			ayna(kafaKutu, sol, 84, 0, -3.4F, -11.1F, -5.8F, 2, 3, 1);       // dikey kolu (yuvarlak görünüş)
		}
		PartDefinition kafa = kok.addOrReplaceChild("kafa", kafaKutu, PartPose.ZERO);
		diken(kafa, "diken1", true, 0, -9, -3, -0.95F, 0, 0);
		diken(kafa, "diken2", true, -2.2F, -9, -1.5F, -1.15F, 0, -0.35F);
		diken(kafa, "diken3", true, 2.2F, -9, -1.5F, -1.15F, 0, 0.35F);
		diken(kafa, "diken4", true, 0, -9, 0.5F, -1.35F, 0, 0);
		diken(kafa, "diken5", false, -3.5F, -8.5F, 1, -1.45F, 0, -0.7F);
		diken(kafa, "diken6", false, 3.5F, -8.5F, 1, -1.45F, 0, 0.7F);
		diken(kafa, "diken7", false, -1.5F, -8.5F, 3, -1.6F, 0, -0.2F);
		diken(kafa, "diken8", false, 1.5F, -8.5F, 3, -1.6F, 0, 0.2F);
		// Gövde: dik yaka, önde ceketin açık kenarları, kemer + toka, sağ kalçada çanta; arkada yarık ceket kuyruğu
		CubeListBuilder govdeKutu = kemer(CubeListBuilder.create(), 0, 12, true)
				.texOffs(36, 12).addBox(-4.5F, -1.2F, -2.5F, 9, 2, 5)
				.texOffs(64, 12).addBox(-5.6F, 7.5F, -1.5F, 2, 3, 3);
		ayna(govdeKutu, false, 74, 12, -4.6F, 0.6F, -2.9F, 2, 11, 1);
		ayna(govdeKutu, true, 74, 12, -4.6F, 0.6F, -2.9F, 2, 11, 1);
		PartDefinition govde = kok.addOrReplaceChild("govde", govdeKutu, PartPose.ZERO);
		govde.addOrReplaceChild("pelerin", CubeListBuilder.create().texOffs(80, 12).addBox(-4.5F, 0, 0, 9, 8, 1),
				PartPose.offsetAndRotation(0, 9, 2.4F, InsanParcalari.PELERIN_EGIM, 0, 0));
		// Eldiven (iki kolda; herKare ana eldekini gizler): önkol kabuğu 5x7x5, parmak plakası, dış yanda sırt ve mavi taş
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", CubeListBuilder.create(), PartPose.ZERO);
			CubeListBuilder eldiven = ayna(CubeListBuilder.create(), sol, 0, 21, -3.5F, 4, -2.5F, 5, 7, 5);
			ayna(eldiven, sol, 20, 21, -3, 8.5F, -3.4F, 4, 2, 1);             // parmak plakası (önde)
			ayna(eldiven, sol, 30, 21, -4.4F, 4.5F, -1, 1, 4, 2);              // dış yanda sırt
			ayna(eldiven, sol, 36, 21, -4.3F, 8.6F, -1, 1, 2, 2);              // dış yanda mavi taş
			kol.addOrReplaceChild("eldiven", eldiven, PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}

	/** Sarı saç dikeni: büyük 2x5x2 (60, 21) ya da küçük 2x3x2 (100, 12); kökü kafada, ucu −y. */
	private static void diken(PartDefinition kafa, String ad, boolean buyuk, float x, float y, float z, float xRot, float yRot, float zRot) {
		kafa.addOrReplaceChild(ad, CubeListBuilder.create().texOffs(buyuk ? 60 : 100, buyuk ? 21 : 12).addBox(-1, buyuk ? -5 : -3, -1, 2, buyuk ? 5 : 3, 2),
				PartPose.offsetAndRotation(x, y, z, xRot, yRot, zRot));
	}

	// --- Kendi klipleri (süreler kasif.json → mcKlipSuresi; düz vuruşta saldırı aralığından) ----------------------------
	// Eldivenli kol sol kol (sol elli oyuncuda ayna); sol kol y+ = içe, z− = yana açılır. Klip tabanı: sol kol 0, sağ kol −18.

	/** Eldiven atışı (düz vuruş): sol kolu yumruk gibi öne uzatır, gövde sağa burulur; 0,2'de geri tepme. */
	public static final Klip ELDIVEN_ATISI = Klip.ozel("eldiven_atisi", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.14F, -88, 14, 0), kd(0.2F, -88, 14, 0), kd(0.26F, -100, 14, 0), k(0.5F, -84, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", tasi(p(0, 0, 0, 0), p(0.14F, 0, 0, -1.5F), pd(0.2F, 0, 0, -1.5F), pd(0.26F, 0, 0, 0.5F), p(0.5F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.14F, 34, 0, 10), k(0.5F, 28, 0, 8), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.14F, 0, -18, 0), k(0.5F, 0, -14, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.14F, 0, 14, 0), k(0.5F, 0, 10, 0), k(1, 0, 0, 0)))
			.build());

	/** Yandan atış (düz vuruş, sırayla): sol kol göğsün önünden yana savrulup ateş eder, gövde sola döner. */
	public static final Klip YANDAN_ATIS = Klip.ozel("yandan_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.1F, -70, 60, 0), kd(0.22F, -90, -16, 0), k(0.5F, -84, -12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.1F, 10, 0, 16), k(0.5F, 14, 0, 14), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.1F, 0, -24, 0), kd(0.22F, 0, 8, 0), k(0.5F, 0, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.1F, 0, 20, 0), k(0.22F, 0, -6, 0), k(1, 0, 0, 0)))
			.build());

	/** Uzun atış (Q, 0,55 sn): ayaklar açık, sol kol dümdüz öne, sağ el sol bileği kavrar; 0,45'te (0,25 sn) atış, tepme. */
	public static final Klip UZUN_ATIS = Klip.ozel("uzun_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -90, 8, 0), kd(0.45F, -90, 8, 0), kd(0.52F, -108, 8, 0), k(0.75F, -88, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -60, -42, 0), kd(0.45F, -60, -42, 0), kd(0.52F, -76, -42, 0), k(0.75F, -60, -42, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 4, -14, 0), kd(0.45F, 4, -14, 0), kd(0.54F, -6, -14, 0), k(0.75F, 2, -12, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.45F, 0, 0, 0), pd(0.54F, 0, 0, 1.5F), p(0.8F, 0, 0, 0), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 4, 12, 0), k(0.75F, 4, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 14, 0, 8), k(0.8F, 14, 0, 8), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -18, 0, -8), k(0.8F, -18, 0, -8), k(1, 0, 0, 0)))
			.build());

	/** Küre fırlatma (W, 0,55 sn): sol el baş üstünden geriye kurulur, 0,45'te (0,25 sn) öne fırlatır, gövde öne eğilir. */
	public static final Klip KURE_FIRLATMA = Klip.ozel("kure_firlatma", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.25F, -165, -10, -20), kd(0.45F, -70, 10, 0), k(0.7F, -56, 8, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.25F, -10, 0, 20), k(0.45F, 20, 0, 12), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.25F, -8, 16, 0), kd(0.45F, 10, -10, 0), k(0.7F, 6, -6, 0), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -10, -10, 0), k(0.45F, 4, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.45F, -22, 0, 0), k(0.7F, -20, 0, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.45F, 12, 0, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Işınlanıp atış (E, 0,6 sn): ışınlanma anlıktır; klip varışı gösterir: çömelik iniş (kollar açık), 0,4'te eldivenle en
	 * yakın hedefi gösterip takip eden oku atar, doğrulur.
	 */
	public static final Klip ISINLANIP_ATIS = Klip.ozel("isinlanip_atis", AnimationDefinition.Builder.withLength(1)
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.08F, 0, 3, 0), p(0.22F, 0, -3, 0), p(0.6F, 0, -2, 0), p(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.08F, 0, 40, 0), k(0.22F, 14, 0, 0), k(0.6F, 8, -10, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.22F, 46, 0, 10), k(0.6F, 40, 0, 10), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.22F, -50, 0, -10), k(0.6F, -44, 0, -10), k(1, 0, 0, 0)))
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.08F, -30, 0, -70), k(0.22F, -20, 0, -50), kd(0.4F, -96, 6, 0), k(0.7F, -88, 6, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.08F, -30, 0, 70), k(0.22F, -10, 0, 40), k(0.6F, 10, 0, 20), k(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.22F, -10, 0, 0), k(0.6F, -4, 10, 0), k(1, 0, 0, 0)))
			.build());

	/**
	 * Dev dalga (R, 1,3 sn): iki el sağ kalçanın yanında birleşir, gövde sağa burulup çömelir; 1 sn yüklenir (titrer),
	 * 0,77'de iki eli birden öne iter, geri tepmeyle bir adım kayar.
	 */
	public static final Klip DEV_DALGA = Klip.ozel("dev_dalga", AnimationDefinition.Builder.withLength(1)
			.addAnimation("sol_kol", don(k(0, 0, 0, 0), k(0.2F, -20, 60, 0), kd(0.5F, -24, 60, 0), kd(0.6F, -20, 60, 0), kd(0.7F, -24, 60, 0),
					kd(0.77F, -20, 60, 0), kd(0.83F, -94, 14, 0), k(0.92F, -88, 12, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_kol", don(k(0, 0, 0, 0), k(0.2F, -10, 20, 20), k(0.77F, -10, 20, 20), kd(0.83F, -76, -16, 0), k(0.92F, -70, -14, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, don(k(0, 0, 0, 0), k(0.2F, 8, 34, 0), k(0.77F, 8, 34, 0), kd(0.85F, -8, -6, 0), k(0.95F, 0, -4, 0), k(1, 0, 0, 0)))
			.addAnimation(Klip.KOK, tasi(p(0, 0, 0, 0), p(0.2F, 0, -2.5F, 0), p(0.77F, 0, -2.5F, 0), pd(0.85F, 0, -1, 3), p(0.95F, 0, -0.5F, 3), p(1, 0, 0, 0)))
			.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.2F, 6, -30, 0), k(0.77F, 6, -30, 0), kd(0.85F, -6, 4, 0), k(1, 0, 0, 0)))
			.addAnimation("sag_bacak", don(k(0, 0, 0, 0), k(0.2F, 20, 0, 12), k(0.95F, 20, 0, 12), k(1, 0, 0, 0)))
			.addAnimation("sol_bacak", don(k(0, 0, 0, 0), k(0.2F, -24, 0, -12), k(0.95F, -24, 0, -12), k(1, 0, 0, 0)))
			.build());
}
