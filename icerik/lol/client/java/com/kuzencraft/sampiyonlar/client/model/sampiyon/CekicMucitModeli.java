package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.omuzluk;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pestamal;

import com.kuzencraft.sampiyonlar.champion.champions.CekicMucit;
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
 * Çekiç Mucit (Parti 21): insan + iki formlu silah. Ek parçalar ikisinde aynı (lacivert-çelik mucit zırhı: yuvarlak omuzluk,
 * camgöbeği çekirdekli göğüs plakası, kemer, önde peştamal, sırtta kısa pelerin, dirseklik, dizlik; doku
 * {@code araclar/model/cekic_mucit.py}). Form silahla ve kliplerle ayrılır ({@link ModelKurucu#bicim}, bayrak
 * {@link CekicMucit#BAYRAK_TOP}):
 * <ul>
 *   <li><b>Çekiç</b> ({@code silah("cekic_mucit")}, iki elle taşıma): düz vuruş ağır çapraz / dikey; 1 sıçrayıp gökten
 *       indirme, 2 çekici göğe kaldırma (kıvılcım halesi), 3 iki elle savurma, 4 (topa geçiş) büyü hareketi.</li>
 *   <li><b>Top</b> ({@code silah("cekic_mucit_top")}): düz vuruş ve 1 ateş etme, 2 siper (devir), 3 büyü fırlatma (kemer),
 *       4 (çekice geçiş).</li>
 * </ul>
 */
@ModelSahibi(CekicMucit.class)
public final class CekicMucitModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.IKI_EL);
		m.silah("cekic_mucit");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_DIKEY);
		m.yuva(0, Klipler.GOKTEN_INDIRME).onizleme(0.14F, 0.27F, 0.6F);
		m.yuva(1, Klipler.GOGE_KALDIRMA);
		m.yuva(2, Klipler.CIFT_EL_SAVURMA);
		m.yuva(3, Klipler.BUYU_FIRLATMA);
		m.geriCagirma(Klipler.DIZ_COKME);
		m.bicim(CekicMucit.BAYRAK_TOP, null, b -> {
			b.ek(tanim(), InsanParcalari::herKare);
			b.insanPozu(TasimaPozu.IKI_EL);
			b.silah("cekic_mucit_top");
			b.duzVurus(Klipler.ATES_ETME);
			b.yuva(0, Klipler.ATES_ETME);
			b.yuva(1, Klipler.SIPER);
			b.yuva(2, Klipler.BUYU_FIRLATMA);
			b.yuva(3, Klipler.BUYU_FIRLATMA);
			b.geriCagirma(Klipler.DIZ_COKME);
		});
	}

	/** Ek parçalar (doku yerleşimi cekic_mucit.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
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
