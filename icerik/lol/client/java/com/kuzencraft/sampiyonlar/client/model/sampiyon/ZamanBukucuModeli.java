package com.kuzencraft.sampiyonlar.client.model.sampiyon;

import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.bacakZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.gogusPlakasi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kemer;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.kolZirhi;
import static com.kuzencraft.sampiyonlar.client.model.InsanParcalari.pelerin;

import com.kuzencraft.sampiyonlar.champion.champions.ZamanBukucu;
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
 * Ekko / Zaman Bükücü (Parti 23): genç zaman mucidi. Doku ve sopa {@code araclar/model/zaman_bukucu.py} (128x64 ek parça,
 * 64x64 sopa), skin {@code araclar/skin/zaman_bukucu.py}.
 * <ul>
 *   <li><b>Ek parçalar</b>: beyaz dikey saç tepesi (taban + yüksek sırt), çapraz kayışlı göğüs koruması, kemer, geriye
 *       savrulan kısa mor atkı ({@code pelerin}: yürüyüşle açılır), sırtta pirinç kutu içinde camgöbeği zaman çekirdeği,
 *       bilezik ve dizlik.</li>
 *   <li><b>Taşıma</b> {@link TasimaPozu#ASA}: sopa yanda.</li>
 *   <li><b>Klipler</b> (kitaplık): düz vuruş sopa savurma sırayla; Q büyü fırlatma, W göğe kaldırma (küreyi kurar), E öne
 *       atılış, R dönerek süpürme (geri sarma patlaması); geri çağırma diz çökme.</li>
 * </ul>
 */
@ModelSahibi(ZamanBukucu.class)
public final class ZamanBukucuModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);
		m.insanPozu(TasimaPozu.ASA);
		m.silah("zaman_bukucu");
		m.duzVurus(Klipler.KILIC_SAVURMA).sirayla(Klipler.MIZRAK_KESME);
		m.yuva(0, Klipler.BUYU_FIRLATMA);
		m.yuva(1, Klipler.GOGE_KALDIRMA);
		m.yuva(2, Klipler.MIZRAK_ATILIS);
		m.yuva(3, Klipler.DONEREK_SUPURME);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	/** Ek parçalar (doku yerleşimi zaman_bukucu.py → PARCALAR ile aynı (u, v)). */
	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		kok.addOrReplaceChild("kafa", CubeListBuilder.create()
				.texOffs(24, 0).addBox(-2, -10, -4, 4, 3, 8)                     // saç tabanı
				.texOffs(0, 0).addBox(-1, -15, -4, 2, 7, 9),                    // yüksek saç sırtı (biraz arkaya)
				PartPose.ZERO);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 16, true), 28, 16, true)
				.texOffs(64, 0).addBox(-3, 1, 2.2F, 6, 7, 3)                       // sırt kutusu
				.texOffs(84, 0).addBox(-2, 2.5F, 5.2F, 4, 4, 1),                   // zaman çekirdeği
				PartPose.ZERO);
		pelerin(govde, 0, 24, 8, 7);
		for (boolean sol : new boolean[] {false, true}) {
			kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 0, 40), PartPose.ZERO);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 40, 40), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}
}
