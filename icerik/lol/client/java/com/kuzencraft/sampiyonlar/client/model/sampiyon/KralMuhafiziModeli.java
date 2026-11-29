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

import com.kuzencraft.sampiyonlar.champion.champions.KralMuhafizi;
import com.kuzencraft.sampiyonlar.client.model.InsanParcalari;
import com.kuzencraft.sampiyonlar.client.model.ModelKurucu;
import com.kuzencraft.sampiyonlar.client.model.ModelSahibi;
import com.kuzencraft.sampiyonlar.client.model.ModelTanimi;
import com.kuzencraft.sampiyonlar.client.model.TasimaPozu;
import com.kuzencraft.sampiyonlar.client.model.anim.Klipler;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Kral Muhafızı: insan türünün bitmiş örneği (oyuncu modeli + zırh ek parçaları + elde büyük kılıç + klipler), hepsi ortak
 * kitaplıktan. Doku ve kılıç {@code araclar/model/kral_muhafizi.py} (128x64 zırh, 64x64 kılıç), skin
 * {@code araclar/skin/kral_muhafizi.py}.
 * <ul>
 *   <li><b>Ek parçalar</b> ({@link InsanParcalari}; özgün, portredeki gibi beyaz-çelik + kraliyet mavisi + altın): altın tepeli
 *       miğfer ve yürürken sallanan mavi tüy; kat kat yuvarlak omuzluk, altın amblemli göğüs plakası, deri kemer ve toka, önde
 *       bacakla açılan peştamal, sırtta yürürken savrulan kısa pelerin; dirseklik, bileklik, uyluk plakası, dizlik.</li>
 *   <li><b>Sürekli poz</b> ({@link TasimaPozu#MUHAFIZ}): kılıç omuzluğun önünde dik taşınır; klip oynarken taşıma pozu
 *       yumuşakça vanilya eşya tutma pozuna geçer (kliplerin tabanı).</li>
 *   <li><b>Klipler</b> ({@link Klipler}, süreleri {@code lol/animasyon.json}): düz vuruş sırayla ağır çapraz / ters / dikey
 *       (saldırı hızıyla hızlanır); Q göğe kaldırma, güçlenen vuruş ağır indirme ({@code ozel(0)}, sunucuda
 *       {@code KralMuhafizi.vurdu}); W siper; E süre boyunca kılıçla dönme (bitince / ölünce sunucu keser); R gökten indirme;
 *       geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(KralMuhafizi.class)
public final class KralMuhafiziModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.MUHAFIZ);
		m.silah("kral_muhafizi");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_TERS, Klipler.AGIR_DIKEY);
		m.yuva(0, Klipler.GOGE_KALDIRMA);
		m.yuva(1, Klipler.SIPER);
		m.yuva(2, Klipler.KILIC_DONME).toplam("sure").tekrar("donus");
		m.yuva(3, Klipler.GOKTEN_INDIRME).onizleme(0.14F, 0.29F, 0.6F); // indirme anı ~0,26
		m.geriCagirma(Klipler.DIZ_COKME);
		m.ozel(KralMuhafizi.ANIM_AGIR_VURUS, Klipler.AGIR_INDIRME);
	}

	/** Ek parçalar (doku yerleşimi kral_muhafizi.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", migfer(CubeListBuilder.create(), 0, 0), PartPose.ZERO);
		tuy(kafa, 60, 0, 40, 6, -10.5F);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 24, true), 0, 32, true), PartPose.ZERO);
		pestamal(govde, 36, 32);
		pelerin(govde, 0, 40);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 80, 26), PartPose.ZERO);
			omuzluk(kol, sol, 80, 0);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 80, 34), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}
}
